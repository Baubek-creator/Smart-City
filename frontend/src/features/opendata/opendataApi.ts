import { apiClient } from '../../api/client';

export interface DatasetSummary {
  id: string;
  slug: string;
  title: string;
  description: string | null;
  category: string | null;
  updateFrequency: string;
}

export async function getDatasets(): Promise<DatasetSummary[]> {
  const { data } = await apiClient.get<DatasetSummary[]>('/opendata/datasets');
  return data;
}

export async function getDataset(slug: string): Promise<unknown> {
  const { data } = await apiClient.get(`/opendata/datasets/${slug}`);
  return data;
}
