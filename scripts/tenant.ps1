# Operator administration of businesses on Windows; see tenant.sh for the actions.
# Runs the shell script with Git Bash, which also ships with Git for Windows.
if (-not (Get-Command bash -ErrorAction SilentlyContinue)) { Write-Error "Install Git for Windows, which provides bash."; exit 1 }
bash "$PSScriptRoot/tenant.sh" @args
exit $LASTEXITCODE
