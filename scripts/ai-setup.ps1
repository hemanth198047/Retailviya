# One-time set-up of the local AI worker on Windows. Needs Python 3.12 or 3.13. Use -Pair to enter a new token.
param([switch]$Pair)
. "$PSScriptRoot/lib.ps1"
$w = Join-Path $Root 'worker'
$python = if ($env:OS -eq 'Windows_NT') { Join-Path $w '.venv\Scripts\python.exe' } else { Join-Path $w '.venv/bin/python' }
$system = if ($env:OS -eq 'Windows_NT') { 'python' } else { 'python3' }
Invoke-Native { & $system -c 'import sys; sys.exit(0 if (3,12) <= sys.version_info < (3,14) else 1)' }
if (-not (Test-Path $python)) { Invoke-Native { & $system -m venv "$w/.venv" } }
Invoke-Native { & $python -m pip install -q -r "$w/requirements.txt" }
if ($Pair -or -not (Test-Path "$w/worker.env")) {
    $url = if ($env:SERVER_URL) { $env:SERVER_URL } else { Read-Host 'Server address (for example https://localhost)' }
    $token = if ($env:WORKER_TOKEN) { $env:WORKER_TOKEN } else {
        $secure = Read-Host 'Worker token (Settings, AI workers)' -AsSecureString
        [Net.NetworkCredential]::new('', $secure).Password
    }
    $lines = @("SERVER_URL=$url", "WORKER_TOKEN=$token")
    $tesseract = 'C:\Program Files\Tesseract-OCR\tesseract.exe'
    if (Test-Path $tesseract) { $lines += "TESSERACT_CMD=$tesseract" }
    Set-Content -Path "$w/worker.env" -Value $lines -Encoding ascii
}
Invoke-Native { & $python "$w/retail_worker.py" --check }
Write-Host 'Set-up finished. Start the worker with .\scripts\ai-start.ps1'
