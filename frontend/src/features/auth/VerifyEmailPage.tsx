import { useEffect, useRef, useState } from 'react';
import { useSearchParams, Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { apiClient } from '../../api/client';

export default function VerifyEmailPage() {
  const { t } = useTranslation();
  const [params] = useSearchParams();
  const token = params.get('token');
  const request = useRef<{ token: string; result: Promise<boolean> } | null>(null);
  const [state, setState] = useState<'pending' | 'success' | 'invalid'>('pending');
  useEffect(() => {
    if (!token) {
      setState('invalid');
      return;
    }
    if (request.current?.token !== token) {
      request.current = {
        token,
        result: apiClient.post('/auth/email-verify', { token }).then(
          () => true,
          () => false,
        ),
      };
    }
    let active = true;
    setState('pending');
    request.current.result.then((ok) => {
      if (active) setState(ok ? 'success' : 'invalid');
    });
    return () => {
      active = false;
    };
  }, [token]);
  return (
    <div className="auth-page">
      <h1>{t('auth.verification.title')}</h1>
      <p role="status">{t('auth.verification.' + state)}</p>
      <Link to="/auth/login">{t('auth.login.submit')}</Link>
    </div>
  );
}
