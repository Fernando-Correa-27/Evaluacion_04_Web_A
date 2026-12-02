param(
    [ValidateSet('proveedor-service','producto-service')][string]$Dependencia = 'proveedor-service',
    [switch]$EsperarCapturas,
    [string]$ChromePath,
    [string]$NewmanPath
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$api = 'http://localhost:8080/api'
$dir = Join-Path $root 'docs/evidencias'
New-Item -ItemType Directory $dir -Force | Out-Null
$evidence = Join-Path $dir "circuit-breaker-$Dependencia.txt"
Set-Content -LiteralPath $evidence -Encoding utf8 -Value "Demostración local $(Get-Date -Format o) | $Dependencia"
$record = Join-Path $root 'logs/processes.json'
$processes = @(Get-Content -Raw -LiteralPath $record | ConvertFrom-Json)
$item = $processes | Where-Object name -eq $Dependencia
if (-not $item) { throw "Inicia el entorno con scripts/start-all.ps1." }

$envFile = Join-Path $root '.env'
if (Test-Path -LiteralPath $envFile) {
    foreach ($line in Get-Content -LiteralPath $envFile) {
        if ($line -match '^\s*(DB_USERNAME|DB_PASSWORD|DB_URL|DB_PROVEEDOR_URL|DB_PRODUCTO_URL|DB_MOVIMIENTO_URL|SPRING_PROFILES_ACTIVE|CONFIG_SERVER_URL|EUREKA_URL)\s*=\s*(.*)\s*$') {
            $name = $Matches[1]
            $value = $Matches[2].Trim().Trim('"').Trim("'")
            if (-not [Environment]::GetEnvironmentVariable($name,'Process')) {
                [Environment]::SetEnvironmentVariable($name,$value,'Process')
            }
        }
    }
}
if (-not $env:DB_USERNAME -or -not $env:DB_PASSWORD) {
    throw 'Define DB_USERNAME y DB_PASSWORD en la sesión o en el .env local para reiniciar la dependencia.'
}
$profile = if ($env:SPRING_PROFILES_ACTIVE) { $env:SPRING_PROFILES_ACTIVE } else { 'dev' }
if ($profile -ne 'dev') { throw 'La demostración requiere el perfil dev y el entorno PowerShell local.' }

$running = Get-CimInstance Win32_Process -Filter "ProcessId = $($item.pid)"
$expectedJar = Join-Path $root "$Dependencia/target/$Dependencia-1.0.0.jar"
$runtimeJar = Join-Path $root "logs/runtime/$Dependencia.jar"
if ($running.Name -ne 'java.exe' -or
    ($running.CommandLine.IndexOf($expectedJar,[StringComparison]::OrdinalIgnoreCase) -lt 0 -and
     $running.CommandLine.IndexOf($runtimeJar,[StringComparison]::OrdinalIgnoreCase) -lt 0)) {
    throw "El PID registrado no corresponde al JAR de $Dependencia en este proyecto."
}
$stamp = [guid]::NewGuid().ToString('N').Substring(0,10)
$isProveedor = $Dependencia -eq 'proveedor-service'
$consumer = if ($isProveedor) { 'http://localhost:8082' } else { 'http://localhost:8083' }
$breaker = if ($isProveedor) { 'proveedorService' } else { 'productoService' }
$prefix = if ($isProveedor) { 'proveedor' } else { 'producto' }

function Log([string]$message) {
    Add-Content -LiteralPath $evidence -Encoding utf8 -Value $message
    Write-Host $message
}
function Http([string]$method,[string]$url,[hashtable]$payload) {
    $options = @{Method=$method; Uri=$url; SkipHttpErrorCheck=$true; TimeoutSec=10}
    if ($payload) {
        $options.ContentType = 'application/json; charset=utf-8'
        $options.Body = $payload | ConvertTo-Json -Compress
    }
    Invoke-WebRequest @options
}
function RequireStatus($response,[int]$status) {
    if ($response.StatusCode -ne $status) { throw "HTTP esperado $status, obtenido $($response.StatusCode): $($response.Content)" }
}
function ResponseText($response) {
    if ($response.Content -is [byte[]]) { return [Text.Encoding]::UTF8.GetString($response.Content) }
    $response.Content
}
function State {
    $response = Http GET "$consumer/actuator/circuitbreakers"
    RequireStatus $response 200
    $state = ((ResponseText $response) | ConvertFrom-Json).circuitBreakers.$breaker.state
    if (-not $state) { throw "Actuator no expuso el estado de $breaker." }
    $state
}
function Capture([string]$url,[string]$name) {
    if (-not $ChromePath) { return }
    $captureFolder = Join-Path $root 'docs/capturas'
    New-Item -ItemType Directory $captureFolder -Force | Out-Null
    $output = Join-Path $captureFolder $name
    $profileDir = Join-Path $root "logs/chrome-$stamp"
    $proc = Start-Process -FilePath $ChromePath -ArgumentList @('--headless','--disable-gpu','--no-first-run','--window-size=1280,780',"`"--user-data-dir=$profileDir`"","`"--screenshot=$output`"",$url) -WindowStyle Hidden -PassThru -Wait -RedirectStandardError (Join-Path $root "logs/chrome-demo-$prefix.log")
    if ($proc.ExitCode -ne 0 -or -not (Test-Path -LiteralPath $output)) {
        throw "Chrome no generó $name."
    }
}
function RestoreDependency {
    $arguments = @('-jar',"`"$expectedJar`"", "--spring.profiles.active=$profile")
    $process = Start-Process -FilePath java -ArgumentList $arguments -WorkingDirectory $root -PassThru -WindowStyle Hidden -RedirectStandardOutput "logs/$Dependencia.log" -RedirectStandardError "logs/$Dependencia-error.log"
    $item.pid = $process.Id
    $processes | ConvertTo-Json | Set-Content -LiteralPath $record -Encoding utf8
    for ($attempt = 0; $attempt -lt 60; $attempt++) {
        if ($process.HasExited) { throw "Falló el reinicio de $Dependencia. Consulta logs/$Dependencia.log." }
        try {
            if ((Invoke-RestMethod "http://localhost:$($item.port)/actuator/health" -TimeoutSec 2).status -eq 'UP') {
                Log "Reinicio de $Dependencia confirmado por su endpoint de salud."
                return
            }
        } catch {}
        Start-Sleep -Seconds 1
    }
    throw "$Dependencia no alcanzó UP."
}

$vendor = Http POST "$api/proveedores" @{documento="CB-$stamp";razonSocial='Proveedor Circuit Breaker'}
RequireStatus $vendor 201
$vendorId = ($vendor.Content | ConvertFrom-Json).id
$productPayload = @{codigo="CB-$stamp";nombre='Producto Circuit Breaker';unidadMedida='UNIDAD';precioUnitario=1;stockMinimo=4;proveedorId=$vendorId}
$product = Http POST "$api/productos" $productPayload
RequireStatus $product 201
$productId = ($product.Content | ConvertFrom-Json).id
$movement = Http POST "$api/movimientos" @{productoId=$productId;tipo='ENTRADA';cantidad=2}
RequireStatus $movement 201
$url = if ($isProveedor) { "$api/productos/$productId" } else { "$api/movimientos/producto/$productId/stock" }
function IsFallback($response) {
    $body = $response.Content | ConvertFrom-Json
    if ($isProveedor) { return $body.proveedor.disponible -eq $false }
    return $body.nombreProducto -eq 'No disponible' -and $null -eq $body.bajoMinimo -and $body.stockActual -eq 2
}

$stopped = $false
try {
    $demoStart = [DateTimeOffset]::Now
    $normal = Http GET $url
    RequireStatus $normal 200
    if ((IsFallback $normal) -or (State) -ne 'CLOSED') { throw 'La llamada inicial requiere la dependencia disponible y el circuito cerrado.' }
    Log "Datos de la demostración: cbProductoId=$productId cbProveedorId=$vendorId"
    Log "Normal GET $url -> HTTP 200 CLOSED $($normal.Content)"
    Capture $url "05-$prefix-normal.png"
    $dependencyProcess = Get-Process -Id $item.pid
    Stop-Process -InputObject $dependencyProcess
    $stopped = $true
    $dependencyProcess.WaitForExit()
    $opened = $false
    for ($attempt = 1; $attempt -le 8; $attempt++) {
        $response = Http GET $url
        RequireStatus $response 200
        if (-not (IsFallback $response)) { throw 'La respuesta no contiene el fallback esperado.' }
        $current = State
        Log "Caída GET $url -> HTTP 200 $current $($response.Content)"
        if ($current -eq 'OPEN') { $opened = $true; break }
    }
    if (-not $opened) { throw 'El circuito no abrió dentro de ocho solicitudes.' }
    if ($isProveedor) {
        $productPayload.codigo = "CB-DOWN-$stamp"
        $write = Http POST "$api/productos" $productPayload
    } else {
        $write = Http POST "$api/movimientos" @{productoId=$productId;tipo='SALIDA';cantidad=1}
    }
    RequireStatus $write 503
    Log "Escritura durante la caída -> HTTP 503 $($write.Content)"
    Log "Circuit Breaker OPEN: $((ResponseText (Http GET "$consumer/actuator/circuitbreakers")))"
    Capture $url "06-$prefix-fallback.png"
    Capture "$consumer/actuator/health/circuitBreakers" "07-$prefix-actuator-open.png"
    if ($NewmanPath) {
        $newmanLog = Join-Path $dir "newman-fallback-$prefix.txt"
        & $NewmanPath run docs/postman/Inventario-Almacen.postman_collection.json -e docs/postman/Inventario-Local.postman_environment.json --folder '06 Circuit Breaker' --folder 'Caída de servicios (503)' --env-var "cbMode=$prefix" --env-var "cbProductoId=$productId" --env-var "cbProveedorId=$vendorId" --env-var "runStamp=$stamp" --color off *> $newmanLog
        if ($LASTEXITCODE) { throw "Newman falló durante la caída. Consulta $newmanLog." }
        Log "Newman comprobó fallback y HTTP 503 durante la caída."
    }
    if ($EsperarCapturas) {
        [void](Read-Host "Captura en Postman GET $url y presiona Entrar para recuperar el servicio")
    }
    RestoreDependency
    $stopped = $false
    $closed = $false
    for ($attempt = 1; $attempt -le 32; $attempt++) {
        $response = Http GET $url
        RequireStatus $response 200
        $current = State
        if (-not (IsFallback $response) -and $current -eq 'CLOSED') {
            Log "Recuperación GET $url -> HTTP 200 $current $($response.Content)"
            $closed = $true
            break
        }
        Start-Sleep -Seconds 1
    }
    if (-not $closed) { throw 'No se recuperó el servicio después de reiniciarlo.' }
    $events = Http GET "$consumer/actuator/circuitbreakerevents/$breaker/STATE_TRANSITION"
    RequireStatus $events 200
    $eventsText = ResponseText $events

    $actualEvents = @((($eventsText | ConvertFrom-Json).circuitBreakerEvents) | Where-Object {
        [DateTimeOffset]::Parse($_.creationTime.Split('[')[0]) -ge $demoStart
    })
    $transitions = $actualEvents | ForEach-Object { $_.stateTransition.Replace('State transition from ','').Replace(' to ','_TO_') }
    foreach ($expected in 'CLOSED_TO_OPEN','OPEN_TO_HALF_OPEN','HALF_OPEN_TO_CLOSED') {
        if ($expected -notin $transitions) { throw "Falta la transición $expected en Actuator." }
    }
    Log "Eventos de transición: $($actualEvents | ConvertTo-Json -Depth 5 -Compress)"
} finally {
    if ($stopped) { RestoreDependency }
    [void](Http DELETE "$api/productos/$productId")
    [void](Http DELETE "$api/proveedores/$vendorId")
}
