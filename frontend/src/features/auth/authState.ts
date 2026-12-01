import { createContext, useContext } from 'react';
import type { UserProfile } from '../../api/types';
import type { LoginResponse } from './authApi';

export interface AuthContextValue {
  user: UserProfile | null;
  /** true while the initial silent-refresh-and-fetch-profile check is still running. */
  loading: boolean;
  login: (email: string, password: string, mfaCode?: string) => Promise<LoginResponse>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<void>;
}

export const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth() must be used within <AuthProvider>');
  return ctx;
}
