import { apiClient } from '../../api/client';

export interface VehicleSnapshot {
  id: string;
  plateNumber: string;
  vehicleType: 'GARBAGE_TRUCK' | 'ROAD_MAINTENANCE' | 'WATER_SERVICE' | 'INSPECTION' | 'OTHER';
  departmentId: string;
  status: 'ACTIVE' | 'MAINTENANCE' | 'INACTIVE';
  latitude: number | null;
  longitude: number | null;
  speedKmh: number | null;
  headingDegrees: number | null;
  lastRecordedAt: string | null;
}

export async function getVehicles(): Promise<VehicleSnapshot[]> {
  const { data } = await apiClient.get<VehicleSnapshot[]>('/fleet/vehicles');
  return data;
}
