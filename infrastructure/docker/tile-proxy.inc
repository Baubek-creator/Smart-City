# Shared settings of the tile proxy locations.
resolver 127.0.0.11 valid=300s ipv6=off;
resolver_timeout 5s;
proxy_ssl_server_name on;
proxy_ssl_verify on;
proxy_ssl_verify_depth 3;
proxy_ssl_trusted_certificate /etc/ssl/certs/ca-certificates.crt;
proxy_set_header Host $proxy_host;
proxy_set_header User-Agent "SmartAlmaty tile proxy";
proxy_set_header Cookie "";
proxy_set_header Referer "";
proxy_hide_header Set-Cookie;
proxy_hide_header Strict-Transport-Security;
proxy_hide_header X-Cache;
proxy_hide_header X-Cache-Hits;
proxy_hide_header Via;
proxy_hide_header Access-Control-Allow-Origin;
proxy_ignore_headers Set-Cookie Vary;
proxy_cache tiles;
proxy_cache_valid 200 7d;
proxy_cache_valid any 1m;
proxy_cache_lock on;
proxy_cache_use_stale error timeout updating;
limit_except GET { deny all; }
