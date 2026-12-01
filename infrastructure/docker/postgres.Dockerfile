# PostGIS + pgvector combined in one image (roadmap Phase 1 database task 1: "use a
# combined image ... or build a small custom Dockerfile layering both extensions").
#
# postgis/postgis:16-3.4 is built on the official postgres:16 (Debian bookworm) image,
# which already has the PGDG apt repository configured — so pgvector's prebuilt Debian
# package is a plain apt install, no compilation needed.
FROM postgis/postgis:16-3.4

RUN apt-get update \
    && apt-get install -y --no-install-recommends postgresql-16-pgvector \
    && rm -rf /var/lib/apt/lists/*

# btree_gist, pgcrypto, pg_trgm ship in postgres-contrib, already present in the base
# image. citext was deliberately dropped from the schema design (see V1 migration
# comment on identity.users.email) so it is intentionally not installed here.
