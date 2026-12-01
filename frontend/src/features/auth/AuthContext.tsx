import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { apiClient, refreshAccessToken } from '../../api/client';
import type { UserProfile } from '../../api/types';
import * as authApi from './authApi';
import { AuthContext } from './authState';

async function fetchProfile(): Promise<UserProfile> {
  const { data } = await apiClient.get<UserProfile>('/users/me');
  return data;
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      // On a hard reload the in-memory access token is gone (by design, see
      // api/tokenStore.ts) — try the httpOnly refresh cookie once before deciding
      // the visitor is unauthenticated.
      const token = await refreshAccessToken();
      if (cancelled) return;
      if (!token) {
        setLoading(false);
        return;
      }
      try {
        const profile = await fetchProfile();
        if (!cancelled) setUser(profile);
      } catch {
        if (!cancelled) setUser(null);
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, []);

  const login = useCallback(async (email: string, password: string, mfaCode?: string) => {
    const result = await authApi.login(email, password, mfaCode);
    if (result.status === 'SUCCESS') {
      // Only a fully SUCCESS login has a token that MfaEnforcementFilter lets through
      // to GET /api/users/me. MFA_SETUP_REQUIRED carries a token too, but it is
      // deliberately scoped to /api/auth/** only until MfaVerifyPage completes
      // enrollment and calls refreshProfile() itself.
      const profile = await fetchProfile();
      setUser(profile);
    }
    return result;
  }, []);

  const logout = useCallback(async () => {
    // Clear the screen first: without a connection the page must not keep showing data.
    setUser(null);
    sessionStorage.clear();
    await authApi.logout().catch(() => undefined);
  }, []);

  const refreshProfile = useCallback(async () => {
    const profile = await fetchProfile();
    setUser(profile);
  }, []);

  const value = useMemo(
    () => ({ user, loading, login, logout, refreshProfile }),
    [user, loading, login, logout, refreshProfile],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
