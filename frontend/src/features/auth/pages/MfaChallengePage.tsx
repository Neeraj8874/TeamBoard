import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, Navigate, useLocation, useNavigate } from 'react-router';
import type { z } from 'zod';
import { ApiError } from '@/shared/api/problem';
import { useAuth } from '@/shared/auth/AuthContext';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { AuthCard } from '@/shared/components/Layout';
import { TextField } from '@/shared/components/TextField';
import { authApi } from '../api';
import { codeSchema } from '../schemas';

type Form = z.infer<typeof codeSchema>;

/** Second sign-in step. The `mfa_pending` token arrives in router state (memory), never in the URL. */
export function MfaChallengePage() {
  const location = useLocation();
  const navigate = useNavigate();
  const { completeSignIn } = useAuth();
  const state = location.state as { mfaToken?: string; returnPath?: string } | null;
  const [failure, setFailure] = useState<unknown>(null);
  const { register, handleSubmit, formState, reset } = useForm<Form>({
    resolver: zodResolver(codeSchema),
  });

  if (!state?.mfaToken) {
    return <Navigate to="/login" replace />;
  }
  const mfaToken = state.mfaToken;

  const submit = handleSubmit(async ({ code }) => {
    setFailure(null);
    try {
      await completeSignIn(await authApi.verifyMfa({ mfaToken, code }));
      await navigate(state.returnPath ?? '/', { replace: true });
    } catch (error) {
      if (error instanceof ApiError && error.is('invalid-mfa-challenge')) {
        await navigate('/login', { replace: true });
        return;
      }
      reset();
      setFailure(error);
    }
  });

  return (
    <AuthCard title="Two-factor verification">
      <form onSubmit={(event) => void submit(event)} className="flex flex-col gap-3" noValidate>
        <p className="text-sm text-slate-600">
          Enter the code from your authenticator app, or one of your backup codes.
        </p>
        <FormError error={failure} />
        <TextField
          label="Code"
          autoComplete="one-time-code"
          error={formState.errors.code?.message}
          {...register('code')}
        />
        <Button type="submit" busy={formState.isSubmitting}>
          Verify
        </Button>
      </form>
      <Link to="/login" className="mt-4 inline-block text-sm text-indigo-700 underline">
        Start over
      </Link>
    </AuthCard>
  );
}
