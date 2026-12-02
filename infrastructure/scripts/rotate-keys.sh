#!/bin/sh
# Rotates the JWT signing key and the MFA encryption key without logging anybody out
# or losing an MFA enrolment (ASVS 11.2.2):
#   - the old JWT public key stays in JWT_PREVIOUS_PUBLIC_KEYS, so tokens signed before
#     the rotation are accepted until they expire (30 minutes);
#   - the old MFA key moves to MFA_ENCRYPTION_PREVIOUS_KEYS; on the next start the backend
#     re-encrypts every MFA secret with the new key.
# After the backend has started once and an hour has passed, the previous keys can be
# emptied with: rotate-keys.sh DIRECTORY --forget-previous
set -eu
dir=${1:?Usage: rotate-keys.sh SECRETS_DIRECTORY [--forget-previous]}
cd "$dir"
if [ "${2:-}" = "--forget-previous" ]; then
  : > JWT_PREVIOUS_PUBLIC_KEYS; : > MFA_ENCRYPTION_PREVIOUS_KEYS
  echo "Previous keys removed. Restart the backend."; exit 0
fi
umask 077
add() { if [ -s "$1" ]; then printf ',%s' "$2" >> "$1"; else printf '%s' "$2" > "$1"; fi; }
add JWT_PREVIOUS_PUBLIC_KEYS "$(cat JWT_PUBLIC_KEY)"
add MFA_ENCRYPTION_PREVIOUS_KEYS "$(cat MFA_ENCRYPTION_KEY)"
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out key.pem
openssl pkcs8 -topk8 -nocrypt -in key.pem -outform DER | openssl base64 -A > JWT_PRIVATE_KEY
openssl pkey -in key.pem -pubout -outform DER | openssl base64 -A > JWT_PUBLIC_KEY
rm -f key.pem
openssl rand -base64 32 | tr -d '[:space:]' > MFA_ENCRYPTION_KEY
chmod 0644 JWT_PRIVATE_KEY JWT_PUBLIC_KEY MFA_ENCRYPTION_KEY JWT_PREVIOUS_PUBLIC_KEYS MFA_ENCRYPTION_PREVIOUS_KEYS
echo "Keys rotated. Restart: docker compose -f infrastructure/docker-compose.prod.yml up -d backend"
