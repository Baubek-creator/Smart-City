import { apiClient } from '../../api/client';

export interface DashboardSummary {
  totalComplaints: number;
  openComplaints: number;
  resolvedComplaints: number;
  totalTasks: number;
  openTasks: number;
  rejectedComplaints: number;
  overdueTasks: number;
  onTimePercent: number | null;
  averageRating: number | null;
  ratedComplaints: number;
  complaintsByStatus: { status: string; count: number }[];
  complaintsByCategory: { categoryId: string; count: number }[];
  complaintsByDistrict: { districtId: string; count: number }[];
  complaintsByMonth: { yearMonth: string; categoryId: string; count: number }[];
  resolutionByDepartment: { departmentId: string; avgResolutionHours: number; resolvedCount: number }[];
}

export async function getSummary(): Promise<DashboardSummary> {
  const { data } = await apiClient.get<DashboardSummary>('/dashboard/summary');
  return data;
}
