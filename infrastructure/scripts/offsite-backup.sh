#!/bin/sh
set -eu
: "${BACKUP_DIR:?Set BACKUP_DIR to the completed backup directory}"
: "${RESTIC_REPOSITORY:?Set RESTIC_REPOSITORY to an initialized remote repository}"
: "${RESTIC_PASSWORD_FILE:?Configure the repository password outside the backup directory}"
case "$RESTIC_REPOSITORY" in s3:*|sftp:*|rest:https://*|azure:*|gs:*|b2:*) ;; *) echo "Remote restic repository required" >&2; exit 2;; esac
cd "$BACKUP_DIR"
latest=''
for manifest in smart-shymkent-*.dump.sha256; do
    [ -f "$manifest" ] && latest="$manifest"
done
[ -n "$latest" ] || { echo "No completed backup" >&2; exit 1; }
sha256sum -c "$latest"
dump=${latest%.sha256}
restic backup --tag smart-shymkent -- "$latest" "$dump" "${dump%.dump}.attachments.tar.gz"
