Empty on purpose. Run `infrastructure/scripts/generate-dev-cert.sh` to populate this
directory with a self-signed `dev.crt` / `dev.key` for local HTTPS testing, or point
`TLS_CERT_DIR` (docker-compose.prod.yml) at your real Let's Encrypt output directory.
Actual certificate/key files are gitignored -- never commit them.
