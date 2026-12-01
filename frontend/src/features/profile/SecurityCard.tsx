import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import * as authApi from '../auth/authApi';
import { useAuth } from '../auth/authState';
import { MAX_PASSWORD, MIN_PASSWORD } from '../auth/passwordRule';
import { errorMessage } from '../../api/errors';

/** Password, two-factor protection and open sessions of the signed-in person. */
export default function SecurityCard() {
  const { t, i18n } = useTranslation();
  const { user, refreshProfile } = useAuth();
  const [sessions, setSessions] = useState<authApi.SessionInfo[]>([]);
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [confirm, setConfirm] = useState('');
  const [enrollment, setEnrollment] = useState<{ secret: string; qrCodePngBase64: string } | null>(null);
  const [code, setCode] = useState('');
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');

  const load = useCallback(
    () =>
      authApi
        .sessions()
        .then(setSessions)
        .catch(() => setSessions([])),
    [],
  );
  useEffect(() => {
    void load();
  }, [load]);

  async function run(work: () => Promise<unknown>, done: string) {
    setBusy(true);
    setMessage('');
    try {
      await work();
      setMessage(done);
      await load();
    } catch (err) {
      setMessage(errorMessage(err, t('fix.saveFailed')));
    } finally {
      setBusy(false);
    }
  }

  function changePassword(event: FormEvent) {
    event.preventDefault();
    void run(async () => {
      await authApi.changePassword(current, next);
      setCurrent('');
      setNext('');
    }, t('security.passwordChanged'));
  }

  return (
    <div className="card section" data-testid="security">
      <h2>{t('security.title')}</h2>
      {message && <p role="status">{message}</p>}
      <form onSubmit={changePassword}>
        <label htmlFor="current-password">{t('security.current')}</label>
        <input
          id="current-password"
          type="password"
          autoComplete="current-password"
          value={current}
          onChange={(e) => setCurrent(e.target.value)}
          required
        />
        <label htmlFor="next-password">{t('auth.fields.newPassword')}</label>
        <input
          id="next-password"
          type="password"
          autoComplete="new-password"
          minLength={MIN_PASSWORD}
          maxLength={MAX_PASSWORD}
          value={next}
          onChange={(e) => setNext(e.target.value)}
          required
        />
        <p className="hint">{t('auth.errors.passwordPolicy')}</p>
        <button type="submit" disabled={busy}>
          {t('security.change')}
        </button>
      </form>

      <h3>{t('security.confirmTitle')}</h3>
      <label htmlFor="confirm-password">{t('security.current')}</label>
      <input
        id="confirm-password"
        type="password"
        autoComplete="off"
        value={confirm}
        onChange={(e) => setConfirm(e.target.value)}
      />

      {!user?.mfaEnabled && (
        <>
          <button
            type="button"
            disabled={busy || !confirm}
            onClick={() => run(async () => setEnrollment(await authApi.enrollMfa(confirm)), '')}
          >
            {t('security.enableMfa')}
          </button>
          {enrollment && (
            <div>
              <img
                src={`data:image/png;base64,${enrollment.qrCodePngBase64}`}
                alt="QR"
                width={180}
                height={180}
              />
              <code>{enrollment.secret}</code>
              <input
                inputMode="numeric"
                maxLength={6}
                value={code}
                onChange={(e) => setCode(e.target.value)}
              />
              <button
                type="button"
                disabled={busy || code.length !== 6}
                onClick={() =>
                  run(async () => {
                    await authApi.verifyMfa(code);
                    setEnrollment(null);
                    await refreshProfile();
                  }, t('security.mfaOn'))
                }
              >
                {t('fix.confirm')}
              </button>
            </div>
          )}
        </>
      )}

      <h3>{t('security.sessions')}</h3>
      <ul>
        {sessions.map((s) => (
          <li key={s.id}>
            {new Date(s.issuedAt).toLocaleString(i18n.language)} · {s.ipAddress} · {s.userAgent?.slice(0, 70)}{' '}
            <button
              type="button"
              disabled={busy || !confirm}
              onClick={() => run(() => authApi.revokeSession(s.id, confirm), t('security.sessionEnded'))}
            >
              {t('security.end')}
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}
