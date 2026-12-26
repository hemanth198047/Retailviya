. "$PSScriptRoot/lib.ps1"
$w = Join-Path $Root 'worker'
$RunDir = Join-Path $Root '.runtime/ai'
$python = if ($env:OS -eq 'Windows_NT') { Join-Path $w '.venv\Scripts\python.exe' } else { Join-Path $w '.venv/bin/python' }
if (-not (Test-Path $python) -or -not (Test-Path "$w/worker.env")) { throw 'Run .\scripts\ai-setup.ps1 first.' }
New-Item -ItemType Directory -Force $RunDir | Out-Null
Start-Tracked 'worker' $python @("`"$(Join-Path $w 'retail_worker.py')`"") $w
Start-Sleep 3
if (-not (Get-Tracked 'worker')) { throw "The AI worker did not start. See $RunDir\worker.err.log" }
Write-Host "AI worker is running. Log: $RunDir\worker.err.log"
