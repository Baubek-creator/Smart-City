import { apiClient } from '../../api/client';

export interface Department {
  id: string;
  code: string;
  name: string;
  description: string | null;
}

export interface Category {
  id: string;
  code: string;
  defaultDepartmentId: string | null;
  requiresGeolocation: boolean;
}

export interface District {
  id: string;
  code: string;
  name: string;
}

export interface MunicipalServiceOption {
  id: string;
  departmentId: string;
  code: string;
  name: string;
  durationMinutes: number;
}

export async function getDepartments(): Promise<Department[]> {
  const { data } = await apiClient.get<Department[]>('/reference-data/departments');
  return data;
}

export async function getCategories(): Promise<Category[]> {
  const { data } = await apiClient.get<Category[]>('/reference-data/categories');
  return data;
}

export async function getDistricts(): Promise<District[]> {
  const { data } = await apiClient.get<District[]>('/reference-data/districts');
  return data;
}

export async function getServices(): Promise<MunicipalServiceOption[]> {
  const { data } = await apiClient.get<MunicipalServiceOption[]>('/reference-data/services');
  return data;
}

// Category codes have no server-side translation table in this pass (see CONTINUATION.md)
// -- labels are resolved here, client-side, in all three supported languages.
const CATEGORY_LABELS: Record<string, Record<string, string>> = {
  ROAD_SURFACE: { kk: 'Жол жамылғысы', ru: 'Дорожное покрытие', en: 'Road surface' },
  STREET_LIGHTING: { kk: 'Көше жарығы', ru: 'Уличное освещение', en: 'Street lighting' },
  WASTE_COLLECTION: { kk: 'Қоқыс жинау', ru: 'Вывоз мусора', en: 'Waste collection' },
  WATER_SUPPLY: { kk: 'Сумен жабдықтау', ru: 'Водоснабжение', en: 'Water supply' },
  EDUCATION_SERVICES: { kk: 'Білім беру қызметтері', ru: 'Услуги образования', en: 'Education services' },
  OTHER: { kk: 'Басқа', ru: 'Другое', en: 'Other' },
};

export function categoryLabel(code: string, language: string): string {
  return CATEGORY_LABELS[code]?.[language] ?? CATEGORY_LABELS[code]?.en ?? code;
}
