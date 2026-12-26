. "$PSScriptRoot/lib.ps1"
$RunDir = Join-Path $Root '.runtime/ai'
Stop-Tracked 'worker'
Write-Host 'AI worker is stopped. Waiting jobs stay queued on the server.'
