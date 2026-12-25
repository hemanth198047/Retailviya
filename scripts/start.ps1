# Usage: .\scripts\start.ps1 dev|test|staging|prod
param([Parameter(Mandatory)][ValidateSet('dev', 'test', 'staging', 'prod')][string]$Environment)
. "$PSScriptRoot/lib.ps1"
Use-Env $Environment
New-EnvFile
Import-EnvFile

if (-not $Native) {
    Invoke-Compose up -d --build --wait
    Write-Host "$EnvName is running at https://$($Settings.SITE_ADDRESS):$($Settings.HTTPS_PORT)"
    return
}

New-Item -ItemType Directory -Force $RunDir | Out-Null
Invoke-Compose up -d --wait db
$gradle = if ($env:GRADLE_CMD) { $env:GRADLE_CMD } elseif ($env:OS -eq 'Windows_NT') { '.\gradlew.bat' } else { './gradlew' }
Push-Location "$Root/backend"; try { Invoke-Native { & $gradle -q bootJar } } finally { Pop-Location }
Push-Location "$Root/web"; try {
    if (-not (Test-Path node_modules)) { Invoke-Native { npm ci } }
    if ($EnvName -eq 'test') { Invoke-Native { npm run build } }
} finally { Pop-Location }

$jar = Join-Path $RunDir 'retailviya.jar'
if (-not (Get-Tracked 'backend')) { Copy-Item "$Root/backend/build/libs/retailviya.jar" $jar -Force }
$env:DB_URL = "jdbc:postgresql://127.0.0.1:$($Settings.DB_PORT)/retailviya"
$env:STORAGE_DIR = Join-Path $RunDir 'storage'
$env:STATIC_DIR = if ($EnvName -eq 'test') { Join-Path $Root 'web/dist' } else { '' }
$env:API_DOCS_ENABLED = 'true'
Start-Tracked 'backend' 'java' @('-jar', "`"$jar`"") $RunDir
Wait-Url "http://127.0.0.1:$($Settings.APP_PORT)/actuator/health" 'backend'

if ($EnvName -eq 'dev') {
    Start-Tracked 'web' 'node' @("`"$(Join-Path $Root 'web/node_modules/vite/bin/vite.js')`"", '--host') "$Root/web"
    Wait-Url "http://127.0.0.1:$($Settings.WEB_PORT)/" 'web'
    Write-Host "dev is running: web http://localhost:$($Settings.WEB_PORT)  API http://localhost:$($Settings.APP_PORT)"
} else {
    Write-Host "test is running at http://localhost:$($Settings.APP_PORT)"
}
