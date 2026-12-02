# syntax=docker/dockerfile:1
# Build context is the repository root (see docker-compose.yml: build.context: .)

# ---- dev stage (docker-compose.override.yml targets this for hot-reload) --------
FROM node:22-alpine AS dev
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
EXPOSE 5173
CMD ["npm", "run", "dev", "--", "--host", "0.0.0.0"]

# ---- build stage ------------------------------------------------------------------
FROM node:22-alpine AS build
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# ---- production stage (default `docker build` target: serves the static SPA + acts
# as the sole reverse proxy / TLS-termination point, per roadmap Phase 1: "plain NGINX
# for TLS termination only, not a full gateway product") -----------------------------
FROM nginx:1.27-alpine AS production
# Deliberately NOT switching to a custom USER here: the official nginx:alpine image
# already runs its worker processes as the unprivileged built-in `nginx` user (its
# master process briefly stays root only to bind the port, nginx's own standard
# privilege-drop model) -- reimplementing that with a Docker-level USER would either
# break binding to port 80 or require extra Linux capabilities for no real benefit.
COPY --from=build /app/dist /usr/share/nginx/html
COPY infrastructure/docker/nginx.conf /etc/nginx/conf.d/default.conf
COPY infrastructure/docker/tile-proxy.inc infrastructure/docker/backend-tls.inc /etc/nginx/conf.d/
EXPOSE 80
