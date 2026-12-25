# Usage: .\scripts\backup.ps1 staging|prod    (dumps are copied as files; PowerShell pipes would corrupt them)
param([Parameter(Mandatory)][ValidateSet('staging', 'prod')][string]$Environment)
. "$PSScriptRoot/lib.ps1"
Use-Env $Environment
Import-EnvFile
$out = Join-Path $Root "backups/$EnvName/$(Get-Date -Format yyyyMMdd-HHmmss)"
New-Item -ItemType Directory -Force $out | Out-Null
Invoke-Compose exec -T db pg_dump -U postgres -Fc -f /tmp/db.dump retailviya
Invoke-Compose cp db:/tmp/db.dump "$out/db.dump"
Invoke-Compose exec -T app tar -C /data -czf /tmp/storage.tgz storage
Invoke-Compose cp app:/tmp/storage.tgz "$out/storage.tgz"
Write-Host "Backup written to $out"
