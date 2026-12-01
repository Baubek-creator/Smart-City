// Mirrors backend enums 1:1 (roadmap Phase 2 frontend task: "mirror enum values as
// TypeScript literal types"). Keep in sync with:
//   - kz.shymkent.smartcity.shared.security.Role
//   - kz.shymkent.smartcity.user.domain.UserType / UserStatus
//   - the CHECK constraints in backend/src/main/resources/db/migration/V1__init_identity_org.sql

export type Role =
  | 'CITIZEN'
  | 'DEPARTMENT_STAFF'
  | 'DEPARTMENT_HEAD'
  | 'CITY_EXECUTIVE'
  | 'SYSTEM_ADMINISTRATOR'
  | 'GIS_ANALYST'
  | 'KNOWLEDGE_CURATOR';

export type UserType = 'STAFF' | 'CITIZEN';

export type UserStatus = 'PENDING_ACTIVATION' | 'ACTIVE' | 'INACTIVE';

export type SupportedLanguage = 'kk' | 'ru' | 'en';

export interface UserProfile {
  userId: string;
  email: string;
  fullName: string | null;
  role: Role;
  userType: UserType;
  departmentId: string | null;
  preferredLanguage: SupportedLanguage;
  mfaEnabled: boolean;
}

// Placeholder literal types for modules not yet implemented server-side (Phases 6-13) —
// declared now so feature UIs can be stubbed against a stable shape; update these the
// moment the corresponding backend module lands.
export type ComplaintStatus =
  'SUBMITTED' | 'UNDER_REVIEW' | 'ASSIGNED' | 'IN_PROGRESS' | 'RESOLVED' | 'REJECTED' | 'CLOSED';

export type TaskStatus = 'UNASSIGNED' | 'ASSIGNED' | 'IN_PROGRESS' | 'BLOCKED' | 'RESOLVED' | 'CLOSED';

export type AppointmentStatus = 'BOOKED' | 'CHECKED_IN' | 'COMPLETED' | 'CANCELLED' | 'NO_SHOW';
