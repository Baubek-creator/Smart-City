import { useEffect, useState } from 'react';
import { apiClient } from '../../api/client';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../auth/authState';

type UserRow = { id: string; email: string; role: string; status: string };
type AuditRow = { id: string; action: string; target_type: string; occurred_at: string };
export default function AdminPage() {
  const { t, i18n } = useTranslation();
  const { user } = useAuth();
  const [confirming, setConfirming] = useState('');
  const [rows, setRows] = useState<UserRow[]>([]);
  const [audit, setAudit] = useState<AuditRow[]>([]);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [page, setPage] = useState(0);
  const [pages, setPages] = useState(0);
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    if (user?.role !== 'SYSTEM_ADMINISTRATOR') return;
    let current = true;
    Promise.all([
      apiClient.get<{ items: UserRow[]; totalPages: number }>('/admin/users', { params: { page } }),
      apiClient.get<AuditRow[]>('/admin/audit'),
    ])
      .then(([u, a]) => {
        if (!current) return;
        setError('');
        setPages(u.data.totalPages);
        setRows(u.data.items);
        setAudit(a.data);
      })
      .catch(() => {
        if (current) setError(t('fix.loadFailed'));
      });
    return () => {
      current = false;
    };
  }, [page, revision, user?.role, t]);
  async function change(id: string, status: string) {
    await run(() => apiClient.patch(`/admin/users/${id}/status`, { status }));
  }
  async function run(work: () => Promise<unknown>) {
    setBusy(true);
    setError('');
    try {
      await work();
      setConfirming('');
      setRevision((v) => v + 1);
    } catch {
      setError(t('fix.saveFailed'));
    } finally {
      setBusy(false);
    }
  }
  if (user?.role !== 'SYSTEM_ADMINISTRATOR')
    return (
      <div className="card section">
        <p>{t('fix.adminOnly')}</p>
      </div>
    );
  return (
    <div className="section">
      <h1>{t('nav.admin')}</h1>
      {error && <p role="alert">{error}</p>}
      <div className="card section">
        <h2>{t('fix.accounts')}</h2>
        <table>
          <thead>
            <tr>
              <th>Email</th>
              <th>{t('personnel.role')}</th>
              <th>{t('complaints.mine.status')}</th>
              <th>{t('fix.action')}</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((u) => (
              <tr key={u.id}>
                <td>{u.email}</td>
                <td>{t(`fix.roles.${u.role}`)}</td>
                <td>{t(`fix.userStatus.${u.status}`)}</td>
                <td>
                  {u.id !== user.userId && (
                    <>
                      <button
                        disabled={busy}
                        onClick={() =>
                          confirming === u.id
                            ? change(u.id, u.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE')
                            : setConfirming(u.id)
                        }
                      >
                        {confirming === u.id
                          ? t('fix.confirm')
                          : u.status === 'ACTIVE'
                            ? t('fix.disable')
                            : t('fix.enable')}
                      </button>
                      <button
                        disabled={busy}
                        onClick={() =>
                          confirming === 'ses' + u.id
                            ? run(() => apiClient.delete(`/admin/users/${u.id}/sessions`))
                            : setConfirming('ses' + u.id)
                        }
                      >
                        {confirming === 'ses' + u.id ? t('fix.confirm') : t('security.endAll')}
                      </button>
                      {u.role !== 'CITIZEN' && (
                        <button
                          disabled={busy}
                          onClick={() =>
                            confirming === 'mfa' + u.id
                              ? run(() => apiClient.post(`/admin/users/${u.id}/reset-mfa`))
                              : setConfirming('mfa' + u.id)
                          }
                        >
                          {confirming === 'mfa' + u.id ? t('fix.confirm') : t('fix.resetMfa')}
                        </button>
                      )}
                    </>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        {pages > 1 && (
          <nav>
            <button disabled={page === 0} onClick={() => setPage(page - 1)}>
              ←
            </button>{' '}
            {page + 1} / {pages}{' '}
            <button disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>
              →
            </button>
          </nav>
        )}
      </div>
      <div className="card section">
        <h2>{t('fix.audit')}</h2>
        <table>
          <thead>
            <tr>
              <th>{t('fix.action')}</th>
              <th>{t('fix.object')}</th>
              <th>{t('fix.time')}</th>
            </tr>
          </thead>
          <tbody>
            {audit.map((a) => (
              <tr key={a.id}>
                <td>{a.action}</td>
                <td>{a.target_type}</td>
                <td>{new Date(a.occurred_at).toLocaleString(i18n.language)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
