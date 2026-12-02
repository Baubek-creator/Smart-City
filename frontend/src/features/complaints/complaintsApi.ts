import { apiClient } from '../../api/client';
import type { ComplaintStatus } from '../../api/types';

export interface AiSuggestion {
  categoryCode: string;
  urgency: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  confidence: number;
  matchedKeywords: string[];
  method: 'LLM' | 'RULE_BASED';
  rationale: string;
}

export interface SubmitComplaintInput {
  categoryCode?: string;
  title: string;
  description: string;
  latitude?: number;
  longitude?: number;
  addressText?: string;
  districtId?: string;
}

export interface SubmitComplaintResult {
  complaintId: string;
  referenceNumber: string;
  anonymousTrackingToken: string | null;
  categoryCode: string;
  aiSuggestion: AiSuggestion | null;
}

export interface ComplaintSummary {
  id: string;
  referenceNumber: string;
  title: string;
  status: ComplaintStatus;
  categoryId: string;
  departmentId: string;
  districtId: string | null;
  anonymous: boolean;
  rating: number | null;
  createdAt: string;
  updatedAt: string;
  slaDueAt: string | null;
  urgency: string | null;
  possibleDuplicate: boolean;
}

export interface ComplaintDetail {
  id: string;
  referenceNumber: string;
  title: string;
  description: string;
  status: ComplaintStatus;
  categoryCode: string | null;
  departmentId: string;
  districtId: string | null;
  latitude: number | null;
  longitude: number | null;
  addressText: string | null;
  anonymous: boolean;
  rating: number | null;
  ratingComment: string | null;
  resolutionNote: string | null;
  createdAt: string;
  updatedAt: string;
  history: {
    fromStatus: ComplaintStatus | null;
    toStatus: ComplaintStatus;
    note: string | null;
    changedAt: string;
  }[];
  attachments: { id: string; fileName: string; contentType: string; sizeBytes: number; createdAt: string }[];
  allowedStatuses: ComplaintStatus[];
  slaDueAt: string | null;
  urgency: string | null;
  aiConfidence: number | null;
  aiRationale: string | null;
  duplicateOfReference: string | null;
  /** Staff only: from when an administrator may delete it; null while it is being handled. */
  deletableAfter: string | null;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export async function submit(input: SubmitComplaintInput): Promise<SubmitComplaintResult> {
  const { data } = await apiClient.post<SubmitComplaintResult>('/complaints', input);
  return data;
}

export async function trackByReference(
  referenceNumber: string,
  secretToken: string,
): Promise<ComplaintDetail> {
  const { data } = await apiClient.get<ComplaintDetail>(
    `/complaints/track/${encodeURIComponent(referenceNumber)}`,
    { headers: { 'X-Complaint-Token': secretToken } },
  );
  return data;
}

export async function trackByAnonymousToken(token: string): Promise<ComplaintDetail> {
  const { data } = await apiClient.get<ComplaintDetail>('/complaints/track/anonymous', {
    headers: { 'X-Complaint-Token': token },
  });
  return data;
}

export async function mine(page = 0, size = 20): Promise<PageResponse<ComplaintSummary>> {
  const { data } = await apiClient.get<PageResponse<ComplaintSummary>>('/complaints/mine', {
    params: { page, size },
  });
  return data;
}

export async function queue(
  filters: { status?: string; departmentId?: string; page?: number; size?: number } = {},
): Promise<PageResponse<ComplaintSummary>> {
  const { data } = await apiClient.get<PageResponse<ComplaintSummary>>('/complaints', { params: filters });
  return data;
}

export async function getById(id: string): Promise<ComplaintDetail> {
  const { data } = await apiClient.get<ComplaintDetail>(`/complaints/${id}`);
  return data;
}

export async function updateStatus(id: string, status: ComplaintStatus, note?: string): Promise<void> {
  await apiClient.patch(`/complaints/${id}/status`, { status, note });
}

/** Administrator only; the server refuses active and recent complaints with 409. */
export async function remove(id: string): Promise<void> {
  await apiClient.delete(`/complaints/${id}`);
}

export async function reassign(id: string, departmentId: string, note?: string): Promise<void> {
  await apiClient.patch(`/complaints/${id}/reassign`, { departmentId, note });
}

export async function attachmentBlob(id: string): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(`/complaints/attachments/${id}`, { responseType: 'blob' });
  return data;
}

export async function rate(id: string, rating: number, comment?: string): Promise<void> {
  await apiClient.post(`/complaints/${id}/rating`, { rating, comment });
}

export async function uploadAttachment(
  id: string,
  file: File,
  anonymousToken?: string | null,
): Promise<void> {
  const form = new FormData();
  form.append('file', file);
  await apiClient.post(`/complaints/${id}/attachments`, form, {
    headers: anonymousToken ? { 'X-Complaint-Token': anonymousToken } : undefined,
  });
}

export async function downloadAttachment(id: string, name: string, token?: string) {
  const response = await apiClient.get<Blob>(`/complaints/attachments/${id}`, {
    responseType: 'blob',
    headers: token ? { 'X-Complaint-Token': token } : undefined,
  });
  const link = document.createElement('a');
  const url = URL.createObjectURL(response.data);
  link.href = url;
  link.download = name;
  link.click();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}
