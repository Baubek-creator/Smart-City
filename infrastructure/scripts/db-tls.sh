#!/bin/sh
# Private CA for the connection between the containers and PostgreSQL. Runs once, keeps existing files.
set -eu
cd /tls
if [ ! -s server.crt ]; then
  umask 077
  openssl req -x509 -newkey rsa:3072 -nodes -days 3650 -subj /CN=smart-shymkent-db-ca -keyout ca.key -out ca.crt
  openssl req -newkey rsa:3072 -nodes -subj /CN=postgres -keyout server.key -out server.csr
  printf 'subjectAltName=DNS:postgres\n' > san.cnf
  openssl x509 -req -in server.csr -CA ca.crt -CAkey ca.key -CAcreateserial -days 825 -extfile san.cnf -out server.crt
  rm -f ca.key server.csr san.cnf ca.srl   # nobody can issue another certificate from this CA
fi
# No plaintext network connections, whatever the client asks for.
printf 'local all all trust\nhostssl all all all scram-sha-256\n' > pg_hba.conf
cp ca.crt /ca/ca.crt
chmod 0644 /ca/ca.crt
chown 999:999 server.key server.crt pg_hba.conf
chmod 0755 /tls
chmod 0600 server.key
chmod 0644 server.crt pg_hba.conf ca.crt
