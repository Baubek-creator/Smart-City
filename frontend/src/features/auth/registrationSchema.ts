import { z } from 'zod';

import { MAX_PASSWORD, MIN_PASSWORD } from './passwordRule.ts';

export const registrationSchema = z
  .object({
    fullName: z.string().min(2),
    email: z.string().email(),
    phone: z.string().optional(),
    password: z.string().min(MIN_PASSWORD).max(MAX_PASSWORD),
    confirmPassword: z.string(),
  })
  .refine((v) => v.password === v.confirmPassword, {
    path: ['confirmPassword'],
    message: 'mismatch',
  });
