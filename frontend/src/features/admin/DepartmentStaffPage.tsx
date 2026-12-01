import { useEffect, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Navigate } from 'react-router-dom';
import { apiClient } from '../../api/client';
import { useAuth } from '../auth/authState';
import { getDepartments, type Department } from '../referencedata/referenceDataApi';

type Member = { userId: string; fullName: string; email: string; role: string };

export default function DepartmentStaffPage() {
  const { t } = useTranslation();
  const { user } = useAuth();
  const admin = user?.role === 'SYSTEM_ADMINISTRATOR';
  const allowed = admin || user?.role === 'DEPARTMENT_HEAD';
  const [departments, setDepartments] = useState<Department[]>([]);
  const [department, select] = useState('');
  const [members, setMembers] = useState<Member[]>([]);
  const [revision, refresh] = useState(0);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    if (admin)
      getDepartments()
        .then(setDepartments)
        .catch(() => setMessage('failed'));
  }, [admin]);
  useEffect(() => {
    let active = true;
    setMembers([]);
    if (allowed && (!admin || department)) {
      apiClient
        .get<Member[]>('/users/staff', { params: admin ? { departmentId: department } : {} })
        .then((r) => {
          if (active) setMembers(r.data);
        })
        .catch(() => {
          if (active) setMessage('failed');
        });
    }
    return () => {
      active = false;
    };
  }, [allowed, admin, department, revision]);
  if (!allowed) return <Navigate to="/staff" replace />;
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const fields = Object.fromEntries(new FormData(form));
    setBusy(true);
    setMessage('');
    try {
      await apiClient.post('/users/staff', {
        ...fields,
        departmentId: admin ? department : null,
        role: admin ? fields.role : 'DEPARTMENT_STAFF',
      });
      form.reset();
      refresh((n) => n + 1);
      setMessage('saved');
    } catch (error) {
      const response = (error as { response?: { data?: { message?: string } } }).response;
      setMessage(response?.data?.message || 'failed');
    } finally {
      setBusy(false);
    }
  }
  return (
    <section className="card section">
      <h1>{t('personnel.title')}</h1>
      {admin && (
        <label>
          {t('personnel.department')}{' '}
          <select value={department} onChange={(e) => select(e.target.value)}>
            <option value="">—</option>
            {departments.map((d) => (
              <option key={d.id} value={d.id}>
                {d.name}
              </option>
            ))}
          </select>
        </label>
      )}
      <ul>
        {members.map((m) => (
          <li key={m.userId}>
            {m.fullName} · {m.email}
          </li>
        ))}
      </ul>
      <form className="section" onSubmit={submit}>
        <label>
          {t('personnel.name')} <input name="fullName" required maxLength={200} />
        </label>
        <label>
          Email <input name="email" type="email" required />
        </label>
        <label>
          {t('personnel.password')}{' '}
          <input
            name="password"
            type="password"
            autoComplete="new-password"
            minLength={10}
            maxLength={72}
            pattern="(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{10,72}"
            required
          />
        </label>
        <small>{t('auth.errors.passwordPolicy')}</small>
        {admin && (
          <label>
            {t('personnel.role')}{' '}
            <select name="role">
              <option value="DEPARTMENT_STAFF">{t('personnel.staff')}</option>
              <option value="DEPARTMENT_HEAD">{t('personnel.head')}</option>
            </select>
          </label>
        )}
        <label>
          {t('personnel.order')} <input name="orderReference" required maxLength={200} />
        </label>
        <button disabled={busy || (admin && !department)}>{t('personnel.add')}</button>
      </form>
      {message && <p role="status">{t('personnel.' + message, { defaultValue: message })}</p>}
    </section>
  );
}
