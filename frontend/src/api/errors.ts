import axios from 'axios';

/** Text for the person: the server's explanation when there is one. */
export function errorMessage(error: unknown, fallback: string): string {
  const message = axios.isAxiosError(error)
    ? (error.response?.data as { message?: unknown } | undefined)?.message
    : undefined;
  return typeof message === 'string' && message ? message : fallback;
}
