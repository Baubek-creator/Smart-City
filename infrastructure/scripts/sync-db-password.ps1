# Makes the role password in an existing database volume match .env. Data is not changed.
# A full backup is written to backups\ first, and nothing happens if the backup fails.
param([string]$Container = 'smart-shymkent-postgres-1')
$ErrorActionPreference = 'Stop'
$root = Resolve-Path (Join-Path $PSScriptRoot '..\..')
$settings = @{}
foreach ($line in Get-Content (Join-Path $root '.env')) {
    if ($line -match '^([A-Z_]+)=(.*)$') { $settings[$Matches[1]] = $Matches[2].Trim() }
}
$user = if ($settings.DB_USER) { $settings.DB_USER } else { 'app_user' }
$db = if ($settings.DB_NAME) { $settings.DB_NAME } else { 'smart_shymkent' }
if (-not $settings.DB_PASSWORD) { throw 'DB_PASSWORD is empty in .env.' }
if ($user -notmatch '^[a-z_][a-z0-9_]*$') { throw 'Unexpected DB_USER.' }

$backups = Join-Path $root 'backups'
New-Item -ItemType Directory -Force $backups | Out-Null
$name = 'before-password-sync-' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '.dump'
docker exec $Container pg_dump -U $user -d $db --format=custom --file=/tmp/backup.dump
if ($LASTEXITCODE -ne 0) { throw 'Backup failed. Nothing was changed.' }
docker cp "${Container}:/tmp/backup.dump" (Join-Path $backups $name)
if ($LASTEXITCODE -ne 0) { throw 'Backup could not be copied. Nothing was changed.' }
docker exec $Container rm /tmp/backup.dump

$quoted = $settings.DB_PASSWORD.Replace("'", "''")
"ALTER ROLE $user PASSWORD '$quoted';" | docker exec -i $Container psql -q -U $user -d $db -v ON_ERROR_STOP=1
if ($LASTEXITCODE -ne 0) { throw 'The password was not changed.' }
Write-Host "Password synchronized. Backup: backups\$name"
