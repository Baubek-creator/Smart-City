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

const PLACE_LABELS: Record<string, Record<string, string>> = {
  ALATAU: { kk: 'Алатау ауданы', ru: 'Алатауский район', en: 'Alatau District' },
  ALMALY: { kk: 'Алмалы ауданы', ru: 'Алмалинский район', en: 'Almaly District' },
  AUEZOV: { kk: 'Әуезов ауданы', ru: 'Ауэзовский район', en: 'Auezov District' },
  BOSTANDYK: { kk: 'Бостандық ауданы', ru: 'Бостандыкский район', en: 'Bostandyk District' },
  MEDEU: { kk: 'Медеу ауданы', ru: 'Медеуский район', en: 'Medeu District' },
  NAURYZBAY: { kk: 'Наурызбай ауданы', ru: 'Наурызбайский район', en: 'Nauryzbay District' },
  TURKSIB: { kk: 'Түрксіб ауданы', ru: 'Турксибский район', en: 'Turksib District' },
  ZHETYSU: { kk: 'Жетісу ауданы', ru: 'Жетысуский район', en: 'Zhetysu District' },
  UTILITIES: { kk: 'ТКШ бөлімі', ru: 'Отдел ЖКХ', en: 'Housing & Utilities Department' },
  ROADS: { kk: 'Жол және көлік бөлімі', ru: 'Отдел дорог и транспорта', en: 'Roads & Transport Department' },
  LANDSCAPING: { kk: 'Абаттандыру бөлімі', ru: 'Отдел благоустройства', en: 'Urban Improvement Department' },
  EDUCATION: { kk: 'Білім бөлімі', ru: 'Отдел образования', en: 'Education Department' },
  DOC_INTAKE: { kk: 'Құжат қабылдау', ru: 'Приём документов', en: 'Document intake appointment' },
};

/** Districts, departments and services come from the server with a code and one name. */
export function placeLabel(item: { code: string; name: string }, language: string): string {
  return PLACE_LABELS[item.code]?.[language.split('-')[0] ?? ''] ?? item.name;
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
