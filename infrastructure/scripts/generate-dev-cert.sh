#!/usr/bin/env bash
# Generates a self-signed TLS certificate for local dev only (roadmap Phase 1 Security
# Considerations). Never use this cert in production -- see Phase 15 / docker-compose.prod.yml
# for the Let's Encrypt/Certbot path.
set -euo pipefail

CERT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../docker/certs" && pwd 2>/dev/null || mkdir -p "$(dirname "${BASH_SOURCE[0]}")/../docker/certs" && cd "$(dirname "${BASH_SOURCE[0]}")/../docker/certs" && pwd)"

openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
    -keyout "$CERT_DIR/dev.key" \
    -out "$CERT_DIR/dev.crt" \
    -subj "/C=KZ/ST=Turkistan/L=Shymkent/O=Smart Shymkent Dev/CN=localhost"

echo "Wrote $CERT_DIR/dev.crt and $CERT_DIR/dev.key"
echo "Next: uncomment the HTTPS server block in infrastructure/docker/nginx.conf,"
echo "then uncomment the certs volume mount in docker-compose.override.yml."
