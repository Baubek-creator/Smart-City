# Backup and restore

The production backup service writes a PostgreSQL custom dump, an archive of the attachments volume and a SHA-256 manifest under BACKUP_DIR. Select a completed .dump with its matching .sha256 manifest. The service retries failed backups after five minutes and keeps successful backups for 30 days.

## Restore drill

Use a PostgreSQL instance with the same extensions and application role as the source. Supply PGHOST, PGUSER and PGPASSWORD to a PostgreSQL client container. Mount the backup directory read-only at /backups and a writable recovery volume at /recovery. Choose a new database name and a new attachments subdirectory.

```sh
RESTORE_DB=smart_shymkent_drill RESTORE_ATTACHMENTS=/recovery/attachments \
  sh /usr/local/bin/restore.sh /backups/smart-shymkent-TIMESTAMP.dump
```

Verify Flyway history, row counts and the contents of a downloaded attachment before switching the backend to the recovered database and volume. A failed drill may leave its new directory or database for inspection. A PostgreSQL dump does not include cluster roles.

## Off-host recovery

On the backup host schedule `sh infrastructure/scripts/offsite-backup.sh` after local backups. Configure BACKUP_DIR, an initialized remote RESTIC_REPOSITORY and RESTIC_PASSWORD_FILE. Keep recovery credentials and the application's encryption and signing keys in a separately recoverable secret store. Grant the backup account append-only access when the storage backend supports it.

On a clean recovery host install the matching PostGIS and vector extensions and provision the runtime role smart_shymkent_app with a fresh password before restoring the dump. Run `restic snapshots --tag smart-shymkent`, choose the snapshot ID, run `restic check --read-data` and restore that ID into an empty directory. Apply the drill above. Verify the application can log in with its runtime role, open a known appeal and read its attachment. Record the timestamp of the newest recovered business transaction, the incident time and the time the service passed those checks. Their differences are the measured data loss window and recovery duration. Coordinate attachment writes during the backup if a single recovery point is required across the DB and filesystem.
