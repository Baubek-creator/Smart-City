import type { ComplaintStatus, TaskStatus, AppointmentStatus } from '../api/types';

// Status/urgency display labels are resolved client-side against small fixed maps
// rather than round-tripped through i18next JSON, since the value sets are enums
// mirrored 1:1 from the backend (see api/types.ts) and this keeps the label and the
// badge color decision defined in exactly one place per enum.

const COMPLAINT_STATUS_LABELS: Record<ComplaintStatus, Record<string, string>> = {
  SUBMITTED: { kk: 'Тіркелді', ru: 'Подана', en: 'Submitted' },
  UNDER_REVIEW: { kk: 'Қаралуда', ru: 'На рассмотрении', en: 'Under review' },
  ASSIGNED: { kk: 'Тағайындалды', ru: 'Назначена', en: 'Assigned' },
  IN_PROGRESS: { kk: 'Орындалуда', ru: 'В работе', en: 'In progress' },
  RESOLVED: { kk: 'Шешілді', ru: 'Решена', en: 'Resolved' },
  REJECTED: { kk: 'Қабылданбады', ru: 'Отклонена', en: 'Rejected' },
  CLOSED: { kk: 'Жабылды', ru: 'Закрыта', en: 'Closed' },
};

const COMPLAINT_STATUS_BADGE: Record<ComplaintStatus, string> = {
  SUBMITTED: 'badge-gray',
  UNDER_REVIEW: 'badge-blue',
  ASSIGNED: 'badge-blue',
  IN_PROGRESS: 'badge-orange',
  RESOLVED: 'badge-green',
  REJECTED: 'badge-red',
  CLOSED: 'badge-gray',
};

const TASK_STATUS_LABELS: Record<TaskStatus, Record<string, string>> = {
  UNASSIGNED: { kk: 'Тағайындалмаған', ru: 'Не назначена', en: 'Unassigned' },
  ASSIGNED: { kk: 'Тағайындалды', ru: 'Назначена', en: 'Assigned' },
  IN_PROGRESS: { kk: 'Орындалуда', ru: 'В работе', en: 'In progress' },
  BLOCKED: { kk: 'Тоқтатылды', ru: 'Заблокирована', en: 'Blocked' },
  RESOLVED: { kk: 'Орындалды', ru: 'Выполнена', en: 'Resolved' },
  CLOSED: { kk: 'Жабылды', ru: 'Закрыта', en: 'Closed' },
};

const TASK_STATUS_BADGE: Record<TaskStatus, string> = {
  UNASSIGNED: 'badge-gray',
  ASSIGNED: 'badge-blue',
  IN_PROGRESS: 'badge-orange',
  BLOCKED: 'badge-red',
  RESOLVED: 'badge-green',
  CLOSED: 'badge-gray',
};

const APPOINTMENT_STATUS_LABELS: Record<AppointmentStatus, Record<string, string>> = {
  BOOKED: { kk: 'Броньдалды', ru: 'Забронировано', en: 'Booked' },
  CHECKED_IN: { kk: 'Тіркеуден өтті', ru: 'Регистрация пройдена', en: 'Checked in' },
  COMPLETED: { kk: 'Аяқталды', ru: 'Завершено', en: 'Completed' },
  CANCELLED: { kk: 'Болдырылмады', ru: 'Отменено', en: 'Cancelled' },
  NO_SHOW: { kk: 'Келмеді', ru: 'Неявка', en: 'No-show' },
};

const APPOINTMENT_STATUS_BADGE: Record<AppointmentStatus, string> = {
  BOOKED: 'badge-blue',
  CHECKED_IN: 'badge-orange',
  COMPLETED: 'badge-green',
  CANCELLED: 'badge-red',
  NO_SHOW: 'badge-red',
};

const URGENCY_LABELS: Record<string, Record<string, string>> = {
  LOW: { kk: 'Төмен', ru: 'Низкая', en: 'Low' },
  MEDIUM: { kk: 'Орташа', ru: 'Средняя', en: 'Medium' },
  HIGH: { kk: 'Жоғары', ru: 'Высокая', en: 'High' },
  CRITICAL: { kk: 'Өте жоғары', ru: 'Критическая', en: 'Critical' },
};

const URGENCY_BADGE: Record<string, string> = {
  LOW: 'badge-gray',
  MEDIUM: 'badge-blue',
  HIGH: 'badge-orange',
  CRITICAL: 'badge-red',
};

function resolve(map: Record<string, Record<string, string>>, key: string, lang: string): string {
  return map[key]?.[lang] ?? map[key]?.en ?? key;
}

export function complaintStatusLabel(status: ComplaintStatus, lang: string): string {
  return resolve(COMPLAINT_STATUS_LABELS, status, lang);
}
export function complaintStatusBadge(status: ComplaintStatus): string {
  return COMPLAINT_STATUS_BADGE[status] ?? 'badge-gray';
}
export function taskStatusLabel(status: TaskStatus, lang: string): string {
  return resolve(TASK_STATUS_LABELS, status, lang);
}
export function taskStatusBadge(status: TaskStatus): string {
  return TASK_STATUS_BADGE[status] ?? 'badge-gray';
}
export function appointmentStatusLabel(status: AppointmentStatus, lang: string): string {
  return resolve(APPOINTMENT_STATUS_LABELS, status, lang);
}
export function appointmentStatusBadge(status: AppointmentStatus): string {
  return APPOINTMENT_STATUS_BADGE[status] ?? 'badge-gray';
}
export function urgencyLabel(urgency: string, lang: string): string {
  return resolve(URGENCY_LABELS, urgency, lang);
}
export function urgencyBadge(urgency: string): string {
  return URGENCY_BADGE[urgency] ?? 'badge-gray';
}

export const COMPLAINT_STATUS_OPTIONS: ComplaintStatus[] = [
  'SUBMITTED',
  'UNDER_REVIEW',
  'ASSIGNED',
  'IN_PROGRESS',
  'RESOLVED',
  'REJECTED',
  'CLOSED',
];
export const TASK_STATUS_OPTIONS: TaskStatus[] = [
  'UNASSIGNED',
  'ASSIGNED',
  'IN_PROGRESS',
  'BLOCKED',
  'RESOLVED',
  'CLOSED',
];
