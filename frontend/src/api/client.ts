import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios';
import { getAccessToken, setAccessToken } from './tokenStore';

// Vite env var, see .env.example — defaults to the local NGINX-proxied backend.
const baseURL = import.meta.env.VITE_API_BASE_URL ?? '/api';

export const apiClient = axios.create({
  baseURL,
  withCredentials: true, // sends the httpOnly refresh_token cookie automatically
});

apiClient.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = getAccessToken();
  if (token) {
    config.headers.set('Authorization', `Bearer ${token}`);
  }
  return config;
});

// Silent-refresh-on-401, per roadmap Phase 3 frontend task 3. A separate axios instance
// (no interceptors) avoids this call itself recursing through the 401 handler below.
const refreshClient = axios.create({ baseURL, withCredentials: true });

let refreshInFlight: Promise<string | null> | null = null;

/** Tabs share one refresh cookie, so only one of them may exchange it at a time. */
function exclusively<T>(work: () => Promise<T>): Promise<T> {
  return navigator.locks ? navigator.locks.request('smart-shymkent-refresh', work) : work();
}

async function requestRefresh(attempt = 0): Promise<string> {
  try {
    const { data } = await refreshClient.post<{ accessToken: string }>('/auth/refresh');
    return data.accessToken;
  } catch (error) {
    // 409: another tab rotated the cookie a moment ago, and the browser already has the new one.
    if (attempt < 2 && axios.isAxiosError(error) && error.response?.status === 409) {
      await new Promise((resolve) => setTimeout(resolve, 300 * (attempt + 1)));
      return requestRefresh(attempt + 1);
    }
    throw error;
  }
}

async function refreshAccessToken(): Promise<string | null> {
  if (!refreshInFlight) {
    refreshInFlight = exclusively(() => requestRefresh())
      .then((token) => {
        setAccessToken(token);
        return token;
      })
      .catch(() => {
        setAccessToken(null);
        return null;
      })
      .finally(() => {
        refreshInFlight = null;
      });
  }
  return refreshInFlight;
}

apiClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const original = error.config as (InternalAxiosRequestConfig & { _retried?: boolean }) | undefined;
    if (error.response?.status === 401 && original && !original._retried) {
      original._retried = true;
      const newToken = await refreshAccessToken();
      if (!newToken && window.location.pathname.startsWith('/staff')) window.location.replace('/auth/login');
      if (newToken) {
        original.headers.set('Authorization', `Bearer ${newToken}`);
        return apiClient(original);
      }
    }
    return Promise.reject(error);
  },
);

export { refreshAccessToken };
