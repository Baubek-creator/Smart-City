import { apiClient } from '../../api/client';
import type { AppointmentStatus } from '../../api/types';
import type { PageResponse } from '../complaints/complaintsApi';

export interface SlotSummary {
  id: string;
  serviceId: string;
  staffId: string | null;
  startsAt: string;
  endsAt: string;
  capacity: number;
  bookedCount: number;
}

export interface AppointmentResponse {
  id: string;
  referenceCode: string;
  timeSlotId: string;
  status: AppointmentStatus;
  bookedAt: string;
  serviceId: string;
  startsAt: string;
  endsAt: string;
  qrCodePngBase64: string | null;
}

export async function getSlots(serviceId: string, from: string, to: string): Promise<SlotSummary[]> {
  const { data } = await apiClient.get<SlotSummary[]>('/appointments/slots', {
    params: { serviceId, from, to },
  });
  return data;
}

export async function generateSlots(
  serviceId: string,
  staffId: string | undefined,
  windowStart: string,
  windowEnd: string,
  capacityPerSlot: number,
): Promise<{ created: number }> {
  const { data } = await apiClient.post<{ created: number }>('/appointments/slots', {
    serviceId,
    staffId,
    windowStart,
    windowEnd,
    capacityPerSlot,
  });
  return data;
}

export async function book(timeSlotId: string): Promise<AppointmentResponse> {
  const { data } = await apiClient.post<AppointmentResponse>('/appointments', { timeSlotId });
  return data;
}

export async function mine(page = 0, size = 20): Promise<PageResponse<AppointmentResponse>> {
  const { data } = await apiClient.get<PageResponse<AppointmentResponse>>('/appointments/mine', {
    params: { page, size },
  });
  return data;
}

export async function forSlot(timeSlotId: string): Promise<AppointmentResponse[]> {
  const { data } = await apiClient.get<AppointmentResponse[]>('/appointments', { params: { timeSlotId } });
  return data;
}

export async function byReference(code: string): Promise<AppointmentResponse> {
  const { data } = await apiClient.get<AppointmentResponse>(
    `/appointments/by-reference/${encodeURIComponent(code)}`,
  );
  return data;
}

export async function cancel(id: string): Promise<void> {
  await apiClient.post(`/appointments/${id}/cancel`);
}

export async function checkIn(id: string): Promise<void> {
  await apiClient.post(`/appointments/${id}/check-in`);
}

export async function complete(id: string): Promise<void> {
  await apiClient.post(`/appointments/${id}/complete`);
}

export async function noShow(id: string): Promise<void> {
  await apiClient.post(`/appointments/${id}/no-show`);
}
