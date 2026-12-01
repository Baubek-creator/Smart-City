import { useEffect, useState } from 'react';
import { apiClient } from '../../api/client';
import { useAuth } from '../auth/authState';

type UserRow = { id: string; email: string; role: string; status: string };
type AuditRow = { id: string; action: string; target_type: string; occurred_at: string };
export default function AdminPage() {
  const { user } = useAuth();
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
        if (current) setError('Unable to load administration data');
      });
    return () => {
      current = false;
    };
  }, [page, revision, user?.role]);
  async function change(id: string, status: string) {
    if (!window.confirm(`Change this account to ${status}?`)) return;
    setBusy(true);
    setError('');
    try {
      await apiClient.patch(`/admin/users/${id}/status`, { status });
      setRevision((v) => v + 1);
    } catch {
      setError('Operation failed or access was denied');
    } finally {
      setBusy(false);
    }
  }
  if (user?.role !== 'SYSTEM_ADMINISTRATOR')
    return (
      <div className="card section">
        <p>Administrator access required.</p>
      </div>
    );
  return (
    <div className="section">
      <h1>Администрирование / Administration</h1>
      {error && <p role="alert">{error}</p>}
      <div className="card section">
        <h2>Учётные записи</h2>
        <table>
          <thead>
            <tr>
              <th>Email</th>
              <th>Role</th>
              <th>Status</th>
              <th>Action</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((u) => (
              <tr key={u.id}>
                <td>{u.email}</td>
                <td>{u.role}</td>
                <td>{u.status}</td>
                <td>
                  {u.id !== user.userId && (
                    <button
                      disabled={busy}
                      onClick={() => change(u.id, u.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE')}
                    >
                      {u.status === 'ACTIVE' ? 'Disable' : 'Activate'}
                    </button>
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
        <h2>Журнал действий / Audit</h2>
        <table>
          <thead>
            <tr>
              <th>Action</th>
              <th>Resource</th>
              <th>Time</th>
            </tr>
          </thead>
          <tbody>
            {audit.map((a) => (
              <tr key={a.id}>
                <td>{a.action}</td>
                <td>{a.target_type}</td>
                <td>{a.occurred_at}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
