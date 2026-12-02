#!/bin/sh
# Private CA for every connection between the containers (ASVS 12.3.3, 12.3.4, 13.2.1).
# Runs once and keeps existing files. The CA key is deleted after issuing, so nobody can
# issue another certificate; to rotate, remove the "pki" volume and start again.
#   /pki/postgres  server certificate of PostgreSQL, client certificates are required
#   /pki/backend   HTTPS server certificate, client certificates for PostgreSQL and the log store
#   /pki/nginx     client certificate nginx shows to the backend
#   /pki/migrate   client certificate of the schema owner for Flyway
#   /pki/backup    client certificate of the schema owner for pg_dump
#   /pki/logs      server certificate of the separate log store
set -eu
: "${DB_USER:?}" "${DB_APP_USER:?}"
cd /pki
umask 077
mkdir -p ca postgres backend nginx migrate backup logs work
if [ ! -s ca/ca.crt ]; then
  cd work
  openssl req -x509 -newkey rsa:3072 -nodes -days 3650 -subj /CN=smart-almaty-internal-ca -keyout ca.key -out ca.crt
  issue() { # name CN subjectAltName extendedKeyUsage
    openssl req -newkey rsa:3072 -nodes -subj "/CN=$2" -keyout "$1.key" -out "$1.csr" 2>/dev/null
    printf 'basicConstraints=CA:FALSE\nkeyUsage=digitalSignature,keyEncipherment\nextendedKeyUsage=%s\n%s\n' "$4" "$3" > "$1.ext"
    openssl x509 -req -in "$1.csr" -CA ca.crt -CAkey ca.key -CAcreateserial -days 825 -sha256 -extfile "$1.ext" -out "$1.crt" 2>/dev/null
  }
  issue postgres-server postgres 'subjectAltName=DNS:postgres' serverAuth
  issue backend-server backend 'subjectAltName=DNS:backend' serverAuth
  issue logs-server logsink 'subjectAltName=DNS:logsink' serverAuth
  issue backend-db "$DB_APP_USER" '' clientAuth
  issue backend-logs backend '' clientAuth
  issue nginx-client nginx '' clientAuth
  issue owner-db "$DB_USER" '' clientAuth
  cp postgres-server.crt ../postgres/server.crt; cp postgres-server.key ../postgres/server.key
  cp backend-server.crt ../backend/server.crt; cp backend-server.key ../backend/server.key
  cp backend-db.crt ../backend/db-client.crt; openssl pkcs8 -topk8 -nocrypt -in backend-db.key -outform DER -out ../backend/db-client.pk8
  cp backend-logs.crt ../backend/logs-client.crt; cp backend-logs.key ../backend/logs-client.key
  cp nginx-client.crt ../nginx/client.crt; cp nginx-client.key ../nginx/client.key
  cp owner-db.crt ../migrate/db-client.crt; openssl pkcs8 -topk8 -nocrypt -in owner-db.key -outform DER -out ../migrate/db-client.pk8
  cp owner-db.crt ../backup/client.crt; cp owner-db.key ../backup/client.key
  cp logs-server.crt ../logs/server.crt; cp logs-server.key ../logs/server.key
  for d in postgres backend nginx migrate backup logs; do cp ca.crt "../$d/ca.crt"; done
  cp ca.crt ../ca/ca.crt
  cd .. && rm -rf work   # the CA key is gone with it
fi
# Encrypted connections only, and every client also proves itself with a certificate whose
# name equals the database role.
printf 'local all all trust\nhostssl all all all scram-sha-256 clientcert=verify-full\n' > postgres/pg_hba.conf
chmod 0755 /pki ca postgres backend nginx migrate backup logs
chmod 0644 */*.crt postgres/pg_hba.conf
chmod 0600 postgres/server.key backend/server.key backend/db-client.pk8 backend/logs-client.key nginx/client.key \
  migrate/db-client.pk8 backup/client.key logs/server.key
chown 999:999 postgres/server.key postgres/pg_hba.conf   # postgres
chown 999:999 backend/server.key backend/db-client.pk8 backend/logs-client.key   # appuser of the backend image
