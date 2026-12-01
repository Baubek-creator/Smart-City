import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { UserPlus } from 'lucide-react';
import * as authApi from './authApi';

import { registrationSchema as schema } from './registrationSchema';
type FormValues = z.infer<typeof schema>;

export default function RegisterPage() {
  const { t, i18n } = useTranslation();
  const [serverError, setServerError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [success, setSuccess] = useState(false);

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<FormValues>({ resolver: zodResolver(schema) });

  const onSubmit = async (values: FormValues) => {
    setSubmitting(true);
    setServerError(null);
    try {
      await authApi.register({
        email: values.email,
        phone: values.phone || undefined,
        password: values.password,
        fullName: values.fullName,
        preferredLanguage: i18n.language,
      });
      setSuccess(true);
    } catch {
      setServerError(t('auth.errors.registrationFailed'));
    } finally {
      setSubmitting(false);
    }
  };

  if (success)
    return (
      <div className="auth-page">
        <h1>{t('auth.register.submitted')}</h1>
        <p>{t('auth.register.nextStep')}</p>
        <Link to="/auth/login">{t('auth.login.submit')}</Link>
      </div>
    );
  return (
    <div className="auth-page">
      <h1>{t('auth.register.title')}</h1>
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <label htmlFor="fullName">{t('auth.fields.fullName')}</label>
        <input id="fullName" {...register('fullName')} />
        {errors.fullName && <p role="alert">{t('auth.errors.fullNameRequired')}</p>}

        <label htmlFor="email">{t('auth.fields.email')}</label>
        <input id="email" type="email" autoComplete="username" {...register('email')} />
        {errors.email && <p role="alert">{t('auth.errors.invalidEmail')}</p>}

        <label htmlFor="phone">{t('auth.fields.phoneOptional')}</label>
        <input id="phone" placeholder="+7XXXXXXXXXX" {...register('phone')} />

        <label htmlFor="password">{t('auth.fields.password')}</label>
        <input id="password" type="password" autoComplete="new-password" {...register('password')} />
        {errors.password && <p role="alert">{t('auth.errors.passwordPolicy')}</p>}

        <label htmlFor="confirmPassword">{t('auth.fields.confirmPassword')}</label>
        <input
          id="confirmPassword"
          type="password"
          autoComplete="new-password"
          {...register('confirmPassword')}
        />
        {errors.confirmPassword && <p role="alert">{t('auth.errors.passwordMismatch')}</p>}

        {serverError && <p role="alert">{serverError}</p>}

        <button type="submit" disabled={submitting}>
          {submitting ? <span className="spinner" aria-hidden="true" /> : <UserPlus size={15} />}
          {t('auth.register.submit')}
        </button>
      </form>
      <p>
        <Link to="/auth/login">{t('auth.register.loginCta')}</Link>
      </p>
    </div>
  );
}
