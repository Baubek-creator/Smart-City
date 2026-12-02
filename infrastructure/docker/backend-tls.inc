# nginx to backend over TLS: the backend certificate must come from the internal CA and name
# "backend", and nginx proves itself with its own certificate (ASVS 12.3.3, 12.3.4, 13.2.1).
proxy_ssl_certificate /etc/nginx/pki/client.crt;
proxy_ssl_certificate_key /etc/nginx/pki/client.key;
proxy_ssl_trusted_certificate /etc/nginx/pki/ca.crt;
proxy_ssl_verify on;
proxy_ssl_verify_depth 2;
proxy_ssl_name backend;
proxy_ssl_server_name on;
proxy_ssl_protocols TLSv1.2 TLSv1.3;
proxy_ssl_session_reuse on;
