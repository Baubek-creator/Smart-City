# Правила доступа HTTP API

Таблица фиксирует аннотации Spring Security на уровне HTTP-метода или контроллера. Фильтры JWT и MFA и проверки владельца, отдела, анонимного секрета или устройства дополнительно ограничивают доступ. Обозначение permitAll() разрешает вызов обработчика. Право прочитать конкретную запись проверяется отдельно в коде приложения.

| HTTP | Маршрут | Правило контроллера |
|---|---|---|
| DELETE | `/api/auth/sessions/{id}` | `isAuthenticated()` |
| GET | `/api/admin/audit` | `hasRole('SYSTEM_ADMINISTRATOR')` |
| GET | `/api/admin/users` | `hasRole('SYSTEM_ADMINISTRATOR')` |
| GET | `/api/ai/chat/{sessionId}` | `permitAll()` |
| GET | `/api/ai/forecast` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
| GET | `/api/appointments/mine` | `hasRole('CITIZEN')` |
| GET | `/api/appointments/slots` | `permitAll()` |
| GET | `/api/appointments` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','SYSTEM_ADMINISTRATOR')` |
| GET | `/api/auth/sessions` | `isAuthenticated()` |
| GET | `/api/complaints/attachments/{attachmentId}` | `permitAll()` |
| GET | `/api/complaints/mine` | `hasRole('CITIZEN')` |
| GET | `/api/complaints/track/anonymous` | `permitAll()` |
| GET | `/api/complaints/track/{referenceNumber}` | `permitAll()` |
| GET | `/api/complaints/{id}` | `isAuthenticated()` |
| GET | `/api/complaints` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
| GET | `/api/dashboard/summary` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
| GET | `/api/fleet/vehicles/{id}/history` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
| GET | `/api/fleet/vehicles` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
| GET | `/api/gis/map/internal` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
| GET | `/api/gis/map` | `permitAll()` |
| GET | `/api/opendata/datasets/{slug}` | `permitAll()` |
| GET | `/api/opendata/datasets` | `permitAll()` |
| GET | `/api/reference-data/categories` | `permitAll()` |
| GET | `/api/reference-data/departments` | `permitAll()` |
| GET | `/api/reference-data/districts` | `permitAll()` |
| GET | `/api/reference-data/services` | `permitAll()` |
| GET | `/api/tasks/mine` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD')` |
| GET | `/api/tasks/{id}` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
| GET | `/api/tasks` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
| GET | `/api/users/me` | `isAuthenticated()` |
| GET | `/api/users/staff` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
| PATCH | `/api/admin/users/{id}/status` | `hasRole('SYSTEM_ADMINISTRATOR')` |
| PATCH | `/api/complaints/{id}/reassign` | `hasAnyRole('DEPARTMENT_HEAD','SYSTEM_ADMINISTRATOR')` |
| PATCH | `/api/complaints/{id}/status` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
| PATCH | `/api/tasks/{id}/assign` | `hasAnyRole('DEPARTMENT_HEAD','SYSTEM_ADMINISTRATOR')` |
| PATCH | `/api/tasks/{id}/status` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD')` |
| POST | `/api/ai/chat` | `permitAll()` |
| POST | `/api/appointments/slots` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','SYSTEM_ADMINISTRATOR')` |
| POST | `/api/appointments/{id}/cancel` | `hasRole('CITIZEN')` |
| POST | `/api/appointments/{id}/check-in` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD')` |
| POST | `/api/appointments/{id}/complete` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD')` |
| POST | `/api/appointments/{id}/no-show` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD')` |
| POST | `/api/appointments` | `hasRole('CITIZEN')` |
| POST | `/api/auth/email-verify` | `permitAll()` |
| POST | `/api/auth/login` | `permitAll()` |
| POST | `/api/auth/logout` | `isAuthenticated()` |
| POST | `/api/auth/mfa/enroll` | `isAuthenticated()` |
| POST | `/api/auth/mfa/verify` | `isAuthenticated()` |
| POST | `/api/auth/password-reset/confirm` | `permitAll()` |
| POST | `/api/auth/password-reset/request` | `permitAll()` |
| POST | `/api/auth/refresh` | `permitAll()` |
| POST | `/api/auth/register` | `permitAll()` |
| POST | `/api/complaints/{id}/attachments` | `permitAll()` |
| POST | `/api/complaints/{id}/rating` | `hasRole('CITIZEN')` |
| POST | `/api/complaints` | `permitAll()` |
| POST | `/api/fleet/vehicles/{id}/device-token` | `hasRole('SYSTEM_ADMINISTRATOR')` |
| POST | `/api/fleet/vehicles/{id}/positions` | `permitAll()` |
| POST | `/api/tasks/{id}/comments` | `hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
| POST | `/api/tasks` | `hasAnyRole('DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')` |
