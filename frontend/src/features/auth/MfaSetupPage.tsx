import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import * as authApi from './authApi';
import { useAuth } from './authState';
import Spinner from '../../components/Spinner';

/**
 * Covers both "MFA Enroll" and "MFA Verify" from the roadmap's Phase 3 UI page list as
 * one two-step flow (rather than two separate routes) — simpler to keep the freshly
 * generated secret in one place instead of round-tripping it through navigation state.
 * Reached only via LoginPage after a MFA_SETUP_REQUIRED login result (mandatory for
 * staff, BR-AUTH-01); the access token held at this point is scoped by
 * MfaEnforcementFilter to /api/auth/** only, so no other page is reachable yet.
 */
export default function MfaSetupPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { refreshProfile } = useAuth();

  const [secret, setSecret] = useState<string | null>(null);
  const [qrDataUri, setQrDataUri] = useState<string | null>(null);
  const [code, setCode] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);

  const enrollment = useRef<ReturnType<typeof authApi.enrollMfa> | null>(null);
  useEffect(() => {
    let active = true;
    enrollment.current ??= authApi.enrollMfa();
    enrollment.current
      .then((res) => {
        if (!active) return;
        setSecret(res.secret);
        setQrDataUri(`data:image/png;base64,${res.qrCodePngBase64}`);
      })
      .catch(() => {
        if (active) setError(t('auth.mfaSetup.enrollFailed'));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [t]);

  const onVerify = async () => {
    setSubmitting(true);
    setError(null);
    try {
      await authApi.verifyMfa(code);
      await refreshProfile();
      navigate('/staff', { replace: true });
    } catch {
      setError(t('auth.mfaSetup.verifyFailed'));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading)
    return (
      <div className="auth-page">
        <Spinner label={t('common.loading')} />
      </div>
    );

  return (
    <div className="auth-page">
      <h1>{t('auth.mfaSetup.title')}</h1>
      <p>{t('auth.mfaSetup.description')}</p>

      {qrDataUri && <img src={qrDataUri} alt={t('auth.mfaSetup.qrAlt')} width={200} height={200} />}

      {secret && (
        <p>
          {t('auth.mfaSetup.manualEntry')}: <code>{secret}</code>
        </p>
      )}

      <label htmlFor="mfa-code">{t('auth.mfaSetup.codeLabel')}</label>
      <input
        id="mfa-code"
        inputMode="numeric"
        maxLength={6}
        value={code}
        onChange={(e) => setCode(e.target.value)}
        placeholder="123456"
      />

      {error && <p role="alert">{error}</p>}

      <button disabled={submitting || code.length !== 6} onClick={onVerify}>
        {t('auth.mfaSetup.confirm')}
      </button>
    </div>
  );
}
