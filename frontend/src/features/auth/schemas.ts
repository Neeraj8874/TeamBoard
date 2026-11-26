import { z } from 'zod';

/** Client-side checks mirror the server's (it re-checks everything, including the common-password list). */
export const PASSWORD_MIN_LENGTH = 12;
const PASSWORD_MAX_LENGTH = 128;

const email = z.email('Enter a valid email address.').max(254);
const newPassword = z
  .string()
  .min(PASSWORD_MIN_LENGTH, `Use at least ${PASSWORD_MIN_LENGTH} characters.`)
  .max(PASSWORD_MAX_LENGTH, `Use at most ${PASSWORD_MAX_LENGTH} characters.`);

export const loginSchema = z.object({
  email,
  password: z.string().min(1, 'Enter your password.').max(PASSWORD_MAX_LENGTH),
});

export const signupSchema = z.object({
  name: z.string().trim().min(1, 'Enter your name.').max(100),
  email,
  password: newPassword,
});

export const emailSchema = z.object({ email });

export const resetSchema = z
  .object({ password: newPassword, confirm: z.string() })
  .refine((values) => values.password === values.confirm, {
    error: 'The passwords do not match.',
    path: ['confirm'],
  });

export const codeSchema = z.object({
  code: z.string().trim().min(6, 'Enter the 6-digit code or a backup code.').max(32),
});

export const linkSchema = z.object({
  password: z.string().min(1, 'Enter your TeamBoard password.').max(PASSWORD_MAX_LENGTH),
});
