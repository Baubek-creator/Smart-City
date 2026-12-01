#!/bin/sh
set -eu
: "${PGHOST:?missing PGHOST}"
: "${PGUSER:?missing PGUSER}"
: "${PGPASSWORD:?missing PGPASSWORD}"
: "${PGDATABASE:?missing PGDATABASE}"
DEST="/backups/smart-shymkent-$(date -u +%Y%m%dT%H%M%SZ).dump"
mkdir -p /backups
# Atomic rename; failed or partial dumps never appear as valid backups.
pg_dump --format=custom --no-owner --file="${DEST}.tmp"
mv "${DEST}.tmp" "$DEST"
# Citizen attachments live outside Postgres; backing up only the database would lose them.
ATTACHMENTS="${DEST%.dump}.attachments.tar.gz"
tar -czf "${ATTACHMENTS}.tmp" -C /attachments .
mv "${ATTACHMENTS}.tmp" "$ATTACHMENTS"
(cd /backups && sha256sum "$(basename "$DEST")" "$(basename "$ATTACHMENTS")") > "${DEST}.sha256.tmp"
mv "${DEST}.sha256.tmp" "${DEST}.sha256"
find /backups -type f \( -name 'smart-shymkent-*.dump' -o -name 'smart-shymkent-*.tar.gz' -o -name 'smart-shymkent-*.sha256' \) -mtime +30 -delete
echo "Backups written to persistent host volume."
