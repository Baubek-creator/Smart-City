# ADR 0002: dev.samstevens.totp for MFA

**Status:** Accepted
**Date:** 2026-08-06

## Context
BR-AUTH-01/02 require mandatory TOTP-based MFA for staff. Needed: secret generation,
QR provisioning, and RFC 6238 code verification, without pulling in an identity
product just for this one feature (see ADR 0001).

## Decision
Use `dev.samstevens.totp` (`TotpService`, `backend/.../auth/infrastructure/`). It
provides `SecretGenerator`, `DefaultCodeVerifier`, and a `ZxingPngQrGenerator` in one
small, dependency-light library, wrapped behind `TotpService` so swapping libraries
later only touches one file.

## Consequences
- Enrollment is a two-step, fail-safe flow: `EnrollMfaUseCase` stores the secret as
  *pending* only; `VerifyMfaUseCase` flips `mfa_enabled` to true only after the user
  proves the secret was captured correctly. A botched enrollment can never lock a
  staff member out.
- No external service dependency -- verification is a pure local computation.
- If this library is abandoned upstream, `TotpService`'s narrow interface
  (`generateSecret`, `generateQrCodePng`, `verifyCode`) is the only surface a
  replacement needs to satisfy.
