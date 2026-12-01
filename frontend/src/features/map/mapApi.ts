import { apiClient } from '../../api/client';

export interface GeoJsonFeature {
  type: 'Feature';
  geometry: { type: string; coordinates: unknown };
  properties: Record<string, unknown>;
}

export interface GeoJsonFeatureCollection {
  type: 'FeatureCollection';
  features: GeoJsonFeature[];
}

export async function getMapData(
  filters: { status?: string; categoryId?: string; districtId?: string; bounds?: string } = {},
  staff = false,
): Promise<GeoJsonFeatureCollection> {
  const { data } = await apiClient.get<GeoJsonFeatureCollection>(staff ? '/gis/map/internal' : '/gis/map', {
    params: filters,
  });
  return data;
}
