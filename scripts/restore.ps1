# Usage: .\scripts\restore.ps1 staging|prod <backup directory>    REPLACES all data in that environment.
param([Parameter(Mandatory)][ValidateSet('staging', 'prod')][string]$Environment,
    [Parameter(Mandatory)][string]$Backup, [switch]$Yes)
. "$PSScriptRoot/lib.ps1"
Use-Env $Environment
Import-EnvFile
$dir = (Resolve-Path $Backup).Path
if (-not (Test-Path "$dir/db.dump") -or -not (Test-Path "$dir/storage.tgz")) { throw 'Not a backup directory.' }
if (-not $Yes -and (Read-Host "This REPLACES all data in '$EnvName'. Type the environment name to continue") -ne $EnvName) {
    throw 'Restore cancelled.'
}
Invoke-Compose stop proxy app
Invoke-Compose up -d --wait db
Invoke-Compose cp "$dir/db.dump" db:/tmp/db.dump
Invoke-Compose exec -T db dropdb -U postgres --force retailviya
Invoke-Compose exec -T db createdb -U postgres -O retailviya_owner retailviya
Invoke-Compose exec -T db pg_restore -U postgres --exit-on-error -d retailviya /tmp/db.dump
Invoke-Compose run --rm --no-deps --user 0:0 -v "${dir}:/backup:ro" --entrypoint sh app -c 'find /data/storage -mindepth 1 -delete && tar -C /data -xzf /backup/storage.tgz && chown -R retailviya /data/storage'
Write-Host "Restored. Start it with .\scripts\start.ps1 $EnvName"
