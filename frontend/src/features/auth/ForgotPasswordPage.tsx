import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useTranslation } from 'react-i18next';
import * as authApi from './authApi';

const schema = z.object({ email: z.string().email() });
type FormValues = z.infer<typeof schema>;

export default function ForgotPasswordPage() {
  const { t } = useTranslation();
  const [done, setDone] = useState(false);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<FormValues>({ resolver: zodResolver(schema) });

  const onSubmit = async (values: FormValues) => {
    // Always shows the same "check your email" confirmation, matching the backend's
    // deliberate refusal to reveal whether an account exists (RequestPasswordResetUseCase).
    await authApi.requestPasswordReset(values.email);
    setDone(true);
  };

  if (done) {
    return (
      <div className="auth-page">
        <h1>{t('auth.forgotPassword.title')}</h1>
        <p>{t('auth.forgotPassword.checkEmail')}</p>
      </div>
    );
  }

  return (
    <div className="auth-page">
      <h1>{t('auth.forgotPassword.title')}</h1>
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <label htmlFor="email">{t('auth.fields.email')}</label>
        <input id="email" type="email" {...register('email')} />
        {errors.email && <p role="alert">{t('auth.errors.invalidEmail')}</p>}
        <button type="submit">{t('auth.forgotPassword.submit')}</button>
      </form>
    </div>
  );
}
