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
import { authApi } from '../api';
import { emailSchema } from '../schemas';

type Form = z.infer<typeof emailSchema>;

export function ForgotPasswordPage() {
  const [done, setDone] = useState(false);
  const [failure, setFailure] = useState<unknown>(null);
  const { register, handleSubmit, formState } = useForm<Form>({
    resolver: zodResolver(emailSchema),
  });

  const submit = handleSubmit(async ({ email }) => {
    setFailure(null);
    try {
      await authApi.forgotPassword(email);
      setDone(true);
    } catch (error) {
      setFailure(error);
    }
  });

  return (
    <AuthCard title="Reset your password">
      {done ? (
        <Alert tone="success">
          If an account uses that address, a reset link is on its way. It is valid for 30 minutes.
        </Alert>
      ) : (
        <form onSubmit={(event) => void submit(event)} className="flex flex-col gap-3" noValidate>
          <FormError error={failure} />
          <TextField
            label="Email"
            type="email"
            autoComplete="email"
            error={formState.errors.email?.message}
            {...register('email')}
          />
          <Button type="submit" busy={formState.isSubmitting}>
            Send reset link
          </Button>
        </form>
      )}
      <Link to="/login" className="mt-4 inline-block text-sm text-indigo-700 underline">
        Back to sign in
      </Link>
    </AuthCard>
  );
}
