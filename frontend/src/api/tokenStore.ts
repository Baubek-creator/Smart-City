/**
 * In-memory-only access token holder (roadmap Phase 3 frontend task 3: "access token
 * in memory, not localStorage, to reduce XSS exposure"). Deliberately NOT React state —
 * this is read by the axios interceptor in client.ts, which lives outside the React
 * tree. AuthContext wraps this module to expose it reactively to components.
 *
 * Because it is memory-only, a hard page reload loses the access token; App's startup
 * effect calls /api/auth/refresh (which relies on the httpOnly refresh cookie) to get a
 * new one silently. That's expected and matches the roadmap's stated token model.
 */
let accessToken: string | null = null;

export function getAccessToken(): string | null {
  return accessToken;
}

export function setAccessToken(token: string | null): void {
  accessToken = token;
}
