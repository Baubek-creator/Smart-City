import { apiClient } from '../../api/client';

export interface ChatResult {
  sessionId: string;
  accessToken: string | null;
  answer: string;
  confidence: number;
  escalated: boolean;
}

export async function chat(
  message: string,
  sessionId: string | null,
  language: string,
  accessToken: string | null,
): Promise<ChatResult> {
  const { data } = await apiClient.post<ChatResult>('/ai/chat', {
    sessionId,
    accessToken,
    message,
    language,
  });
  return data;
}

export interface TranscriptMessage {
  role: 'USER' | 'ASSISTANT';
  content: string;
  confidence: number | null;
}

/** Replay a conversation kept in local storage. An unknown/stale id returns []. */
export async function history(sessionId: string, accessToken: string | null): Promise<TranscriptMessage[]> {
  const { data } = await apiClient.get<TranscriptMessage[]>(`/ai/chat/${sessionId}`, {
    headers: accessToken ? { 'X-Chat-Access': accessToken } : {},
  });
  return data;
}

export interface ForecastPoint {
  yearMonth: string;
  predictedCount: number;
  method: string;
}

export interface ForecastResult {
  points: ForecastPoint[];
  dataQuality: string;
}

export async function forecast(months = 6): Promise<ForecastResult> {
  const { data } = await apiClient.get<ForecastResult>('/ai/forecast', { params: { months } });
  return data;
}
