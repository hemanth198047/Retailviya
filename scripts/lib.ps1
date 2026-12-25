# Shared by the Windows scripts. Docker Desktop is required; dev and test also need Java 21 and Node.js 22.
$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot

function New-Secret {
    $bytes = New-Object byte[] 24
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    ($bytes | ForEach-Object { $_.ToString('x2') }) -join ''
}

function Use-Env([string]$Name) {
    $script:EnvName = $Name
    $script:EnvFile = Join-Path $Root "deploy/env/$Name.env"
    $script:RunDir = Join-Path $Root ".runtime/$Name"
    $script:Native = $Name -in 'dev', 'test'
}

function New-EnvFile {
    if (Test-Path $EnvFile) { return }
    $lines = @("POSTGRES_PASSWORD=$(New-Secret)", "DB_OWNER_PASSWORD=$(New-Secret)", "DB_APP_PASSWORD=$(New-Secret)", 'ALLOW_REGISTRATION=true')
    $lines += switch ($EnvName) {
        'dev' { 'APP_PORT=8080', 'WEB_PORT=5173', 'DB_PORT=5433', 'DB_MODE=docker' }
        'test' { 'APP_PORT=8180', 'DB_PORT=5434', 'DB_MODE=docker' }
        'staging' { 'SITE_ADDRESS=localhost', 'HTTP_PORT=8081', 'HTTPS_PORT=8443' }
        'prod' { 'SITE_ADDRESS=localhost', 'HTTP_PORT=80', 'HTTPS_PORT=443' }
    }
    Set-Content -Path $EnvFile -Value $lines -Encoding ascii
    Write-Host "Created $EnvFile with new passwords."
}

function Import-EnvFile {
    if (-not (Test-Path $EnvFile)) { throw "$EnvFile does not exist. Start the environment first." }
    $script:Settings = @{}
    foreach ($line in Get-Content $EnvFile) {
        if ($line -match '^\s*([A-Z_]+)=(.*)$') {
            $Settings[$Matches[1]] = $Matches[2]
            Set-Item "env:$($Matches[1])" $Matches[2]
        }
    }
}

function Invoke-Native([scriptblock]$Command) {
    & $Command
    if ($LASTEXITCODE -ne 0) { throw "Command failed with exit code $LASTEXITCODE" }
}

function Invoke-Compose {
    $file = if ($Native) { 'deploy/compose.dev.yml' } else { 'deploy/compose.yml' }
    $all = @('compose', '-p', "retailviya-$EnvName", '--env-file', $EnvFile, '-f', (Join-Path $Root $file)) + $args
    & docker @all
    if ($LASTEXITCODE -ne 0) { throw "docker compose $($args -join ' ') failed" }
}

# A process counts as ours only if it has the start time recorded when it was launched.
function Get-Tracked([string]$Name) {
    $file = Join-Path $RunDir "$Name.pid"
    if (-not (Test-Path $file)) { return $null }
    $id, $ticks = (Get-Content $file) -split ' '
    $p = Get-Process -Id $id -ErrorAction SilentlyContinue
    if ($p -and $p.StartTime.Ticks -eq [long]$ticks) { $p }
}

function Start-Tracked([string]$Name, [string]$Exe, [string[]]$Arguments, [string]$Dir) {
    if (Get-Tracked $Name) { Write-Host "$Name is already running."; return }
    $opts = @{ FilePath = $Exe; ArgumentList = $Arguments; WorkingDirectory = $Dir; PassThru = $true
        RedirectStandardOutput = (Join-Path $RunDir "$Name.log"); RedirectStandardError = (Join-Path $RunDir "$Name.err.log") }
    if ($env:OS -eq 'Windows_NT') { $opts.WindowStyle = 'Hidden' }
    $p = Start-Process @opts
    Set-Content (Join-Path $RunDir "$Name.pid") "$($p.Id) $($p.StartTime.Ticks)"
}

function Stop-Tracked([string]$Name) {
    $p = Get-Tracked $Name
    if ($p) { Stop-Process -Id $p.Id -Force; $p.WaitForExit(15000) | Out-Null; Write-Host "Stopped $Name." }
    $file = Join-Path $RunDir "$Name.pid"
    if (Test-Path -LiteralPath $file -PathType Leaf) { Remove-Item -LiteralPath $file }
}

function Wait-Url([string]$Url, [string]$Name) {
    foreach ($i in 1..90) {
        try { Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3 | Out-Null; return } catch { }
        if (-not (Get-Tracked $Name)) { break }
        Start-Sleep 1
    }
    throw "$Name did not start. See $RunDir\$Name.log and $Name.err.log"
}
