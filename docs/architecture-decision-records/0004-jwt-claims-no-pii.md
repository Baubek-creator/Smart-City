# ADR 0004: JWT access tokens carry no PII, and no fine-grained permissions

**Status:** Accepted
**Date:** 2026-08-06

## Context
SR-JWT-01/02 require access tokens to avoid embedding PII. Reconstructing a full
`UserPrincipal` purely from a JWT's claims would otherwise be tempting (email, name,
etc., to avoid a DB round trip on every request).

## Decision
`JwtTokenProvider` embeds only `sub` (user id), `role`, and an optional `deptId` claim
-- no email, no name, no phone. `identity.users.email` is looked up separately by any
endpoint that actually needs it (e.g. `GET /api/users/me`). Supplementary,
per-user permission grants (`identity.user_supplementary_permissions`) are
deliberately NOT embedded in the token either, to keep it small and immediately
revocable; `UserPrincipal` built from a JWT always has an empty supplementary-permission
set for now.

## Consequences
- Tokens stay small and free of anything that would matter if logged or leaked
  accidentally (e.g. in a proxy access log).
- `@PreAuthorize("hasRole(...)")` checks work purely off the token; anything that
  needs a supplementary permission grant additionally requires a DB lookup -- not yet
  implemented (Phase 4 scope, see CONTINUATION.md). Document this explicitly rather
  than silently under-enforcing: until Phase 4 wires up a per-request supplementary
  permission lookup, only the 7 fixed roles are enforceable via `@PreAuthorize`.
