import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import * as authApi from './authApi';

const passwordRule = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{10,}$/;
const schema = z.object({ newPassword: z.string().regex(passwordRule) });
type FormValues = z.infer<typeof schema>;

export default function ResetPasswordPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const token = params.get('token') ?? '';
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
    } catch {
      setServerError(t('auth.errors.resetLinkInvalid'));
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
