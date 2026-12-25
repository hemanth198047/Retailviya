# Usage: .\scripts\stop.ps1 dev|test|staging|prod    (data is kept)
param([Parameter(Mandatory)][ValidateSet('dev', 'test', 'staging', 'prod')][string]$Environment)
. "$PSScriptRoot/lib.ps1"
Use-Env $Environment
Import-EnvFile
if ($Native) { Stop-Tracked 'web'; Stop-Tracked 'backend'; Invoke-Compose stop db } else { Invoke-Compose stop }
Write-Host "$EnvName is stopped. Its data is kept."
