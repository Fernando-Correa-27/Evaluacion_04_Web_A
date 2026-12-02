param([string]$GatewayUrl = 'http://localhost:8080', [ValidateRange(3, 32)][int]$Solicitudes = 8)
$ErrorActionPreference = 'Stop'
$api = $GatewayUrl.TrimEnd('/') + '/api'
$stamp = [Guid]::NewGuid().ToString('N').Substring(0, 10)
function Crear([string]$route, [hashtable]$payload) {
    Invoke-RestMethod -Method Post -Uri "$api/$route" -ContentType application/json -Body ($payload | ConvertTo-Json -Compress)
}
function Concurrentes([long]$productId, [string]$type, [int]$quantity, [int]$count) {
    $endpoint = "$api/movimientos"
    $body = @{productoId=$productId; tipo=$type; cantidad=$quantity} | ConvertTo-Json -Compress
    $workers = 1..$count | ForEach-Object {
        Start-ThreadJob -ThrottleLimit $count -ArgumentList $endpoint,$body -ScriptBlock {
            param($endpoint, $body)
            $response = Invoke-WebRequest -Uri $endpoint -Method Post -ContentType application/json -Body $body -SkipHttpErrorCheck -TimeoutSec 20
            [pscustomobject]@{ Status = [int]$response.StatusCode; Body = $response.Content }
        }
    }
    try { $workers | Receive-Job -Wait -ErrorAction Stop }
    finally { $workers | Remove-Job -Force }
}

$supplier = Crear proveedores @{documento="CC-$stamp";razonSocial='Proveedor concurrencia'}
$product = Crear productos @{codigo="CC-$stamp";nombre='Producto concurrencia';unidadMedida='UNIDAD';precioUnitario=1;stockMinimo=0;proveedorId=$supplier.id}
$id = $product.id
try {
    $inputs = @(Concurrentes $id ENTRADA 5 2)
    Write-Output "Entradas concurrentes al crear la fila de control: $($inputs.Status -join ', ')"
    if ($inputs.Count -ne 2 -or @($inputs | Where-Object Status -ne 201).Count) {
        throw "Las dos entradas iniciales deben crearse: $($inputs.Body -join ' | ')"
    }
    $outputs = @(Concurrentes $id SALIDA 4 $Solicitudes)
    $accepted = @($outputs | Where-Object Status -eq 201).Count
    $rejected = @($outputs | Where-Object Status -eq 422).Count
    $stock = Invoke-RestMethod "$api/movimientos/producto/$id/stock"
    Write-Output "Solicitudes de salida: $Solicitudes. Aceptadas 201: $accepted. Rechazadas 422: $rejected."
    Write-Output "Entradas: $($stock.totalEntradas). Salidas: $($stock.totalSalidas). Stock: $($stock.stockActual)."
    if ($accepted -ne 2 -or $rejected -ne ($Solicitudes - 2) -or
        $stock.totalEntradas -ne 10 -or $stock.totalSalidas -ne 8 -or $stock.stockActual -ne 2) {
        throw "Invariante de stock incumplido: $($outputs.Body -join ' | ')"
    }
} finally {
    Invoke-RestMethod -Method Delete -Uri "$api/productos/$id" | Out-Null
    Invoke-RestMethod -Method Delete -Uri "$api/proveedores/$($supplier.id)" | Out-Null
}
