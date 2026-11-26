import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link } from 'react-router';
import type { z } from 'zod';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { AuthCard } from '@/shared/components/Layout';
import { TextField } from '@/shared/components/TextField';
import { useFragmentToken } from '@/shared/hooks/useFragmentToken';
import { authApi } from '../api';
import { PASSWORD_MIN_LENGTH, resetSchema } from '../schemas';

type Form = z.infer<typeof resetSchema>;

export function ResetPasswordPage() {
  const token = useFragmentToken();
  const [done, setDone] = useState(false);
  const [failure, setFailure] = useState<unknown>(null);
  const { register, handleSubmit, formState } = useForm<Form>({
    resolver: zodResolver(resetSchema),
  });

  const submit = handleSubmit(async ({ password }) => {
    if (!token) {
      return;
    }
    setFailure(null);
    try {
      await authApi.resetPassword({ token, newPassword: password });
      setDone(true);
    } catch (error) {
      setFailure(error);
    }
  });

  return (
    <AuthCard title="Choose a new password">
      {!token ? (
        <Alert tone="error">This link is incomplete. Open it again from your email.</Alert>
      ) : null}
      {done ? (
        <Alert tone="success">Your password was changed and every session was signed out.</Alert>
      ) : (
        <form onSubmit={(event) => void submit(event)} className="flex flex-col gap-3" noValidate>
          <FormError error={failure} />
          <TextField
            label="New password"
            type="password"
            autoComplete="new-password"
            hint={`At least ${PASSWORD_MIN_LENGTH} characters.`}
            error={formState.errors.password?.message}
            {...register('password')}
          />
          <TextField
            label="Repeat the new password"
            type="password"
            autoComplete="new-password"
            error={formState.errors.confirm?.message}
            {...register('confirm')}
          />
          <Button type="submit" busy={formState.isSubmitting} disabled={!token}>
            Set password
          </Button>
        </form>
      )}
      <Link to="/login" className="mt-4 inline-block text-sm text-indigo-700 underline">
        Go to sign in
      </Link>
    </AuthCard>
  );
}
