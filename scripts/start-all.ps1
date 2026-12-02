param([switch]$SkipBuild)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$envFile = Join-Path $root '.env'
if (Test-Path -LiteralPath $envFile) {
  foreach ($line in Get-Content -LiteralPath $envFile) {
    if ($line -match '^\s*(DB_USERNAME|DB_PASSWORD|DB_URL|DB_PROVEEDOR_URL|DB_PRODUCTO_URL|DB_MOVIMIENTO_URL|SPRING_PROFILES_ACTIVE|CONFIG_SERVER_URL|EUREKA_URL|CORS_ALLOWED_ORIGINS|FRONTEND_URL|VITE_API_URL)\s*=\s*(.*)\s*$') {
      $value = $Matches[2].Trim().Trim('"').Trim("'")
      $name = $Matches[1]
      if (-not [Environment]::GetEnvironmentVariable($name,'Process')) {
        [Environment]::SetEnvironmentVariable($name,$value,'Process')
      }
    }
  }
}
$activeProfile = if ($env:SPRING_PROFILES_ACTIVE) { $env:SPRING_PROFILES_ACTIVE } else { 'dev' }
if ($activeProfile -notin @('dev','prod')) { throw 'SPRING_PROFILES_ACTIVE debe ser dev o prod.' }
if (-not $env:DB_USERNAME -or -not $env:DB_PASSWORD) { throw "Define DB_USERNAME y DB_PASSWORD como variables de entorno antes de iniciar el perfil $activeProfile." }
if (-not ($env:DB_URL -or $env:DB_PROVEEDOR_URL -or $env:DB_PRODUCTO_URL -or $env:DB_MOVIMIENTO_URL) -and -not (Test-NetConnection localhost -Port 3306 -InformationLevel Quiet)) { throw 'MySQL no responde en localhost:3306. Inicia MySQL 8.4 y vuelve a ejecutar el script.' }
$ports = @(8080,8081,8082,8083,8761,8888,5173)
$occupied = Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object { $ports -contains $_.LocalPort }
if ($occupied) { $occupied | Select-Object LocalPort,OwningProcess | Format-Table; throw 'Hay puertos requeridos ocupados. No se detuvo ningún proceso.' }
New-Item -ItemType Directory -Path 'logs' -Force | Out-Null
if (-not $SkipBuild) { & .\mvnw.cmd -q -DskipTests package; if ($LASTEXITCODE -ne 0) { throw 'Falló la compilación Maven.' } }
$pids = [System.Collections.Generic.List[object]]::new()
function Start-ServiceProcess([string]$Name,[string]$Jar,[int]$Port) {
  $path = Join-Path $root $Jar
  $javaArgs = @('-jar',"`"$path`"")
  if ($Name -eq 'config-server') { $javaArgs += '--spring.profiles.active=native' }
  else { $javaArgs += "--spring.profiles.active=$activeProfile" }
  $process = Start-Process -FilePath 'java' -ArgumentList $javaArgs -WorkingDirectory $root -PassThru -WindowStyle Hidden -RedirectStandardOutput (Join-Path $root "logs/$Name.log") -RedirectStandardError (Join-Path $root "logs/$Name-error.log")
  $script:pids.Add([pscustomobject]@{name=$Name;pid=$process.Id;port=$Port})
  return $process
}
function Wait-ServiceHealth([string]$Name,[int]$Port,$process) {
  for ($i=0; $i -lt 75; $i++) {
    Start-Sleep -Seconds 1
    try { $health=Invoke-RestMethod "http://localhost:$Port/actuator/health" -TimeoutSec 2; if ($health.status -eq 'UP') { Write-Host "$Name UP en :$Port"; return } } catch {}
    if ($process.HasExited) { throw "$Name terminó durante el arranque. Revisa logs/$Name-error.log" }
  }
  throw "$Name no alcanzó estado UP en 75 segundos. Revisa logs/$Name*.log"
}
function Wait-EurekaUp([string]$Application) {
  for ($i=0; $i -lt 45; $i++) {
    try {
      $registry = [xml](Invoke-WebRequest 'http://localhost:8761/eureka/apps' -Headers @{Accept='application/xml'} -TimeoutSec 2).Content
      $registered = @($registry.applications.application | Where-Object { $_.name -eq $Application -and @($_.instance | Where-Object { $_.status -eq 'UP' }).Count -gt 0 })
      if ($registered.Count -gt 0) { Write-Host "$Application registrado UP en Eureka"; return }
    } catch {}
    Start-Sleep -Seconds 1
  }
  throw "$Application no se registró UP en Eureka. Revisa logs/eureka-server.log."
}
try {
  $config = Start-ServiceProcess 'config-server' 'config-server/target/config-server-1.0.0.jar' 8888
  Wait-ServiceHealth 'config-server' 8888 $config
  $eureka = Start-ServiceProcess 'eureka-server' 'eureka-server/target/eureka-server-1.0.0.jar' 8761
  Wait-ServiceHealth 'eureka-server' 8761 $eureka

  $domainServices = @(
    @{ name = 'proveedor-service'; port = 8081 }
    @{ name = 'producto-service'; port = 8082 }
    @{ name = 'movimiento-service'; port = 8083 }
  )
  foreach ($service in $domainServices) {
    $name = $service.name
    $service.process = Start-ServiceProcess $name "$name/target/$name-1.0.0.jar" $service.port
  }
  foreach ($service in $domainServices) {
    Wait-ServiceHealth $service.name $service.port $service.process
    Wait-EurekaUp $service.name.ToUpperInvariant()
  }

  $gateway = Start-ServiceProcess 'api-gateway' 'api-gateway/target/api-gateway-1.0.0.jar' 8080
  Wait-ServiceHealth 'api-gateway' 8080 $gateway
  Wait-EurekaUp 'API-GATEWAY'
  $node = (Get-Command node.exe).Source
  $vite = Join-Path $root 'frontend/node_modules/vite/bin/vite.js'
  $ui = Start-Process -FilePath $node -ArgumentList @($vite,'--host','127.0.0.1','--port','5173') -WorkingDirectory (Join-Path $root 'frontend') -PassThru -WindowStyle Hidden -RedirectStandardOutput (Join-Path $root 'logs/frontend.log') -RedirectStandardError (Join-Path $root 'logs/frontend-error.log')
  $pids.Add([pscustomobject]@{name='frontend';pid=$ui.Id;port=5173})
  $frontendUp = $false
  for ($attempt = 0; $attempt -lt 30; $attempt++) {
    if ($ui.HasExited) { throw 'Vite terminó durante el arranque. Revisa logs/frontend-error.log.' }
    try {
      if ((Invoke-WebRequest 'http://127.0.0.1:5173/' -TimeoutSec 3).StatusCode -eq 200) {
        $frontendUp = $true
        break
      }
    } catch {}
    Start-Sleep -Seconds 1
  }
  if (-not $frontendUp) { throw 'Vite no respondió en :5173.' }
  $pids | ConvertTo-Json | Set-Content -LiteralPath 'logs/processes.json' -Encoding utf8
  Write-Host 'Frontend iniciado en http://localhost:5173'
} catch {
  $pids | ForEach-Object { Stop-Process -Id $_.pid -ErrorAction SilentlyContinue }
  throw
}
