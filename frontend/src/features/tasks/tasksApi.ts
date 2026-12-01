import { apiClient } from '../../api/client';
import type { Role, TaskStatus } from '../../api/types';
import type { PageResponse } from '../complaints/complaintsApi';

export interface StaffDirectoryEntry {
  userId: string;
  fullName: string;
  email: string;
  role: Role;
  departmentId: string;
}

/** Backs the Assign control on the task queue -- see the backend's
 *  {@code user.application.ListStaffUseCase} javadoc for why this small endpoint exists. */
export async function listStaff(departmentId?: string): Promise<StaffDirectoryEntry[]> {
  const { data } = await apiClient.get<StaffDirectoryEntry[]>('/users/staff', {
    params: departmentId ? { departmentId } : {},
  });
  return data;
}

export interface TaskSummary {
  id: string;
  complaintId: string | null;
  title: string;
  status: TaskStatus;
  assigneeId: string | null;
  departmentId: string;
  slaDueAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface TaskDetail extends TaskSummary {
  allowedStatuses: TaskStatus[];
  description: string | null;
  slaPaused: boolean;
  history: {
    fromStatus: TaskStatus | null;
    toStatus: TaskStatus;
    reason: string | null;
    changedAt: string;
  }[];
  comments: { id: string; authorId: string | null; body: string; internal: boolean; createdAt: string }[];
}

export async function createManual(
  title: string,
  description: string,
  departmentId: string,
): Promise<{ taskId: string }> {
  const { data } = await apiClient.post<{ taskId: string }>('/tasks', { title, description, departmentId });
  return data;
}

export async function queue(
  filters: { status?: string; departmentId?: string; page?: number; size?: number } = {},
) {
  const { data } = await apiClient.get<PageResponse<TaskSummary>>('/tasks', { params: filters });
  return data;
}

export async function mine(filters: { status?: string; page?: number; size?: number } = {}) {
  const { data } = await apiClient.get<PageResponse<TaskSummary>>('/tasks/mine', { params: filters });
  return data;
}

export async function getById(id: string): Promise<TaskDetail> {
  const { data } = await apiClient.get<TaskDetail>(`/tasks/${id}`);
  return data;
}

export async function assign(id: string, assigneeId: string): Promise<void> {
  await apiClient.patch(`/tasks/${id}/assign`, { assigneeId });
}

export async function updateStatus(id: string, status: TaskStatus, reason?: string): Promise<void> {
  await apiClient.patch(`/tasks/${id}/status`, { status, reason });
}

export async function addComment(id: string, body: string, internal = true): Promise<void> {
  await apiClient.post(`/tasks/${id}/comments`, { body, internal });
}
