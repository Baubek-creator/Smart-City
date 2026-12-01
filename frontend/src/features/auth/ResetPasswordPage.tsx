import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import * as authApi from './authApi';
import { errorMessage } from '../../api/errors';
import { useLinkToken } from './useLinkToken';
import { MAX_PASSWORD, MIN_PASSWORD } from './passwordRule';

const schema = z.object({ newPassword: z.string().min(MIN_PASSWORD).max(MAX_PASSWORD) });
type FormValues = z.infer<typeof schema>;

export default function ResetPasswordPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const token = useLinkToken();
  const [serverError, setServerError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<FormValues>({ resolver: zodResolver(schema) });

  const onSubmit = async (values: FormValues) => {
    setServerError(null);
    try {
      await authApi.confirmPasswordReset(token, values.newPassword);
      navigate('/auth/login', { replace: true, state: { passwordReset: true } });
    } catch (err) {
      setServerError(errorMessage(err, t('auth.errors.resetLinkInvalid')));
    }
  };

  if (!token) {
    return (
      <div className="auth-page">
        <p role="alert">{t('auth.errors.resetLinkInvalid')}</p>
      </div>
    );
  }

  return (
    <div className="auth-page">
      <h1>{t('auth.resetPassword.title')}</h1>
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <label htmlFor="newPassword">{t('auth.fields.newPassword')}</label>
        <input id="newPassword" type="password" autoComplete="new-password" {...register('newPassword')} />
        {errors.newPassword && <p role="alert">{t('auth.errors.passwordPolicy')}</p>}
        {serverError && <p role="alert">{serverError}</p>}
        <button type="submit">{t('auth.resetPassword.submit')}</button>
      </form>
    </div>
  );
}
