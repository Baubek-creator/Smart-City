# ADR 0001: Spring Security + JWT instead of Keycloak

**Status:** Accepted
**Date:** 2026-08-06

## Context
v1 of this project specified Keycloak as a dedicated Identity Service, giving RBAC,
MFA, and token issuance out of the box. Running it means deploying, configuring, and
being able to explain a whole extra product (its own database, its own admin console,
its own upgrade cadence) for a solo-developer, thesis-timeline project.

## Decision
Implement authentication directly with Spring Security: RS256 JWT access tokens,
opaque hashed refresh tokens in `identity.sessions`, Argon2id password hashing, a
hand-rolled TOTP MFA flow (`dev.samstevens.totp`), and method-level `@PreAuthorize` for
authorization. See `backend/.../auth/` for the implementation.

## Consequences
- Fewer moving parts to deploy, configure, and defend in front of a committee.
- All security-critical logic is now first-party code the author fully understands and
  can explain line-by-line -- a stronger defense position than "Keycloak handles it."
- Loses Keycloak's admin UI, social login, and federation support. None of these are
  requirements for this project.
- The full authorization surface now rests on one layer (`@PreAuthorize`), not two
  (v1 also had gateway-level checks). This is explicitly compensated for by a planned
  Phase 14 ArchUnit rule asserting every controller method carries an authorization
  annotation -- see CONTINUATION.md.
