import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useNavigate, Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { LogIn } from 'lucide-react';
import { useAuth } from './authState';

const schema = z.object({
  email: z.string().email(),
  password: z.string().min(1),
});
type FormValues = z.infer<typeof schema>;

export default function LoginPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { login } = useAuth();
  const [mfaRequired, setMfaRequired] = useState(false);
  const [credentials, setCredentials] = useState<FormValues | null>(null);
  const [mfaCode, setMfaCode] = useState('');
  const [serverError, setServerError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<FormValues>({ resolver: zodResolver(schema) });

  // Single source of truth for calling the backend: exactly one /api/auth/login request
  // per attempt, whether or not an MFA code is being supplied this time.
  const attemptLogin = async (values: FormValues, code?: string) => {
    setSubmitting(true);
    setServerError(null);
    try {
      const result = await login(values.email, values.password, code);
      if (result.status === 'MFA_REQUIRED') {
        setMfaRequired(true);
        setCredentials(values);
      } else if (result.status === 'MFA_SETUP_REQUIRED') {
        navigate('/auth/mfa-setup', { replace: true });
      } else {
        navigate('/', { replace: true });
      }
    } catch {
      setServerError(t('auth.errors.invalidCredentials'));
    } finally {
      setSubmitting(false);
    }
  };

  const onSubmit = (values: FormValues) => attemptLogin(values);

  const onSubmitMfa = async () => {
    if (!credentials) return;
    await attemptLogin(credentials, mfaCode);
  };

  if (mfaRequired) {
    return (
      <div className="auth-page">
        <h1>{t('auth.mfa.title')}</h1>
        <p>{t('auth.mfa.description')}</p>
        <input
          inputMode="numeric"
          maxLength={6}
          value={mfaCode}
          onChange={(e) => setMfaCode(e.target.value)}
          placeholder="123456"
        />
        {serverError && <p role="alert">{serverError}</p>}
        <button disabled={submitting || mfaCode.length !== 6} onClick={onSubmitMfa}>
          {t('auth.mfa.verify')}
        </button>
      </div>
    );
  }

  return (
    <div className="auth-page">
      <h1>{t('auth.login.title')}</h1>
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <label htmlFor="email">{t('auth.fields.email')}</label>
        <input
          id="email"
          aria-invalid={!!errors.email}
          aria-describedby={errors.email ? 'email-error' : undefined}
          type="email"
          autoComplete="username"
          {...register('email')}
        />
        {errors.email && (
          <p id="email-error" role="alert">
            {t('auth.errors.invalidEmail')}
          </p>
        )}

        <label htmlFor="password">{t('auth.fields.password')}</label>
        <input
          id="password"
          aria-invalid={!!errors.password}
          aria-describedby={errors.password ? 'password-error' : undefined}
          type="password"
          autoComplete="current-password"
          {...register('password')}
        />
        {errors.password && (
          <p id="password-error" role="alert">
            {t('auth.errors.passwordRequired')}
          </p>
        )}

        {serverError && <p role="alert">{serverError}</p>}

        <button type="submit" disabled={submitting}>
          {submitting ? <span className="spinner" aria-hidden="true" /> : <LogIn size={15} />}
          {t('auth.login.submit')}
        </button>
      </form>
      <p>
        <Link to="/auth/forgot-password">{t('auth.login.forgotPassword')}</Link>
      </p>
      <p>
        <Link to="/auth/register">{t('auth.login.registerCta')}</Link>
      </p>
    </div>
  );
}
