#!/bin/sh
# Creates random production secrets, one file per secret. Never overwrites an existing file.
set -eu
dir=${1:?Usage: generate-secrets.sh DIRECTORY}
mkdir -p "$dir"; chmod 0700 "$dir"; cd "$dir"
new() { [ -s "$1" ] || { tr -d '[:space:]' > "$1.tmp"; mv "$1.tmp" "$1"; chmod 0644 "$1"; }; }
openssl rand -hex 32 | new DB_PASSWORD
openssl rand -hex 32 | new DB_APP_PASSWORD
openssl rand -base64 32 | new MFA_ENCRYPTION_KEY
openssl rand -hex 16 | new BOOTSTRAP_ADMIN_PASSWORD
if [ ! -s JWT_PRIVATE_KEY ]; then
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out key.pem
  openssl pkcs8 -topk8 -nocrypt -in key.pem -outform DER | openssl base64 -A | new JWT_PRIVATE_KEY
  openssl pkey -in key.pem -pubout -outform DER | openssl base64 -A | new JWT_PUBLIC_KEY
  rm -f key.pem
fi
# Earlier keys after a rotation (rotate-keys.sh); empty until the first rotation.
for name in MAIL_PASSWORD OPENAI_API_KEY JWT_PREVIOUS_PUBLIC_KEYS MFA_ENCRYPTION_PREVIOUS_KEYS; do [ -e "$name" ] || { : > "$name"; chmod 0644 "$name"; }; done
echo "Secrets are in $dir. Write the SMTP password into MAIL_PASSWORD. Keep a protected copy of MFA_ENCRYPTION_KEY."
