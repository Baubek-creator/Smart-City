import { useTranslation } from 'react-i18next';
import { useAuth } from '../auth/authState';
import SecurityCard from './SecurityCard';

/** Two-letter avatar seed from a full name (first + last initial), falling back
 *  to the email's first character. Mirrors the helper in StaffLayout. */
function initials(name?: string | null, email?: string | null): string {
  if (name && name.trim()) {
    const parts = name.trim().split(/\s+/);
    return ((parts[0]?.[0] ?? '') + (parts[1]?.[0] ?? '')).toUpperCase() || name[0]!.toUpperCase();
  }
  return (email?.[0] ?? '?').toUpperCase();
}

export default function ProfilePage() {
  const { t } = useTranslation();
  const { user } = useAuth();
  if (!user) return null;

  return (
    <div className="profile-page">
      <div className="page-header">
        <h1>{t('profile.title')}</h1>
      </div>

      <div className="card profile-card">
        <div className="profile-identity">
          <span className="profile-avatar">{initials(user.fullName, user.email)}</span>
          <div>
            <div className="profile-name">{user.fullName ?? user.email}</div>
            <div className="profile-email">{user.email}</div>
          </div>
          <span className="role-badge">{t(`fix.roles.${user.role}`)}</span>
        </div>

        <dl className="detail-list">
          <dt>{t('auth.fields.email')}</dt>
          <dd>{user.email}</dd>
          <dt>{t('auth.fields.fullName')}</dt>
          <dd>{user.fullName ?? '—'}</dd>
          <dt>{t('profile.role')}</dt>
          <dd>{t(`fix.roles.${user.role}`)}</dd>
          <dt>{t('profile.mfaStatus')}</dt>
          <dd>
            <span className={`badge ${user.mfaEnabled ? 'badge-green' : 'badge-gray'}`}>
              {user.mfaEnabled ? t('profile.mfaEnabled') : t('profile.mfaDisabled')}
            </span>
          </dd>
        </dl>
      </div>
      <SecurityCard />
    </div>
  );
}
