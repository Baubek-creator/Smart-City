#!/bin/sh
set -eu
: "${PGUSER:?Set PGUSER to the restore administrator}"
: "${RESTORE_DB:?Set RESTORE_DB to a new database name}"
: "${RESTORE_ATTACHMENTS:?Set RESTORE_ATTACHMENTS to a new directory}"
dump=${1:?Pass the database .dump file}
case "$RESTORE_DB" in -*|postgres|template0|template1) exit 2 ;; esac
cd "$(dirname "$dump")"
dump=$(basename "$dump")
manifest="$dump.sha256"
# Old manifests contain absolute paths. Read only the two local archive names.
[ "$(wc -l < "$manifest")" -eq 2 ]
archive=$(awk 'NR==2 {sub(/^.*\//,"",$2); print $2}' "$manifest")
case "$archive" in smart-shymkent-*.tar.gz) ;; *) exit 2 ;; esac
[ "$(awk 'NR==1 {sub(/^.*\//,"",$2); print $2}' "$manifest")" = "$dump" ]
awk -v db="$dump" -v files="$archive" '{print $1 "  " (NR==1 ? db : files)}' "$manifest" | sha256sum -c -
pg_restore --list "$dump" >/dev/null
tar -tzf "$archive" >/dev/null
mkdir "$RESTORE_ATTACHMENTS"
tar -xzf "$archive" -C "$RESTORE_ATTACHMENTS"
createdb -- "$RESTORE_DB"
pg_restore --exit-on-error --single-transaction --no-owner --dbname="$RESTORE_DB" "$dump"
printf 'Restored database %s and attachments in %s\n' "$RESTORE_DB" "$RESTORE_ATTACHMENTS"
