import { apiClient } from '../../api/client';
import { setAccessToken } from '../../api/tokenStore';
import type { Role } from '../../api/types';

export interface LoginResponse {
  status: 'SUCCESS' | 'MFA_REQUIRED' | 'MFA_SETUP_REQUIRED';
  userId: string;
  accessToken: string | null; // present for SUCCESS and MFA_SETUP_REQUIRED, null for MFA_REQUIRED
}

export async function login(email: string, password: string, mfaCode?: string): Promise<LoginResponse> {
  const { data } = await apiClient.post<LoginResponse>('/auth/login', { email, password, mfaCode });
  if (data.accessToken) {
    setAccessToken(data.accessToken);
  }
  return data;
}

export async function register(input: {
  email: string;
  phone?: string;
  password: string;
  fullName: string;
  preferredLanguage?: string;
}): Promise<{ userId: string }> {
  const { data } = await apiClient.post<{ userId: string }>('/auth/register', input);
  return data;
}

export async function logout(): Promise<void> {
  await apiClient.post('/auth/logout');
  setAccessToken(null);
}

export async function requestPasswordReset(email: string): Promise<void> {
  await apiClient.post('/auth/password-reset/request', { email });
}

export async function confirmPasswordReset(token: string, newPassword: string): Promise<void> {
  await apiClient.post('/auth/password-reset/confirm', { token, newPassword });
}

export async function enrollMfa(): Promise<{ secret: string; qrCodePngBase64: string }> {
  const { data } = await apiClient.post<{ secret: string; qrCodePngBase64: string }>('/auth/mfa/enroll');
  return data;
}

export async function verifyMfa(code: string): Promise<{ accessToken: string }> {
  const { data } = await apiClient.post<{ accessToken: string }>('/auth/mfa/verify', { code });
  setAccessToken(data.accessToken);
  return data;
}

// Only meaningful once a UserProfile has been fetched: exposed here so components
// don't need to import shared/security.Role's frontend mirror separately.
export function isStaffRole(role: Role): boolean {
  return role !== 'CITIZEN';
}
