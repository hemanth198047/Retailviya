param([Parameter(Mandatory)][ValidateSet('dev', 'test', 'staging', 'prod')][string]$Environment)
. "$PSScriptRoot/lib.ps1"
Use-Env $Environment
Import-EnvFile
if (-not $Native) { Invoke-Compose ps; return }
foreach ($name in 'backend', 'web') {
    if ($name -eq 'web' -and $EnvName -eq 'test') { continue }
    $p = Get-Tracked $name
    if ($p) { Write-Host "${name}: running (pid $($p.Id))" } else { Write-Host "${name}: stopped" }
}
