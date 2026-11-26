import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, Navigate } from 'react-router';
import type { z } from 'zod';
import { useAuth } from '@/shared/auth/AuthContext';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { AuthCard } from '@/shared/components/Layout';
import { TextField } from '@/shared/components/TextField';
import { authApi } from '../api';
import { OAuthButtons } from '../components/OAuthButtons';
import { loginSchema } from '../schemas';
import { useReturnPath, useSignInResult } from '../useSignIn';

type Form = z.infer<typeof loginSchema>;

export function LoginPage() {
  const { status } = useAuth();
  const returnPath = useReturnPath();
  const handleResult = useSignInResult();
  const [failure, setFailure] = useState<unknown>(null);
  const { register, handleSubmit, formState } = useForm<Form>({
    resolver: zodResolver(loginSchema),
  });

  if (status === 'authenticated') {
    return <Navigate to={returnPath} replace />;
  }

  const submit = handleSubmit(async (values) => {
    setFailure(null);
    try {
      await handleResult(await authApi.login(values));
    } catch (error) {
      setFailure(error);
    }
  });

  return (
    <AuthCard title="Sign in to TeamBoard">
      <form onSubmit={(event) => void submit(event)} className="flex flex-col gap-3" noValidate>
        <FormError error={failure} />
        <TextField
          label="Email"
          type="email"
          autoComplete="email"
          error={formState.errors.email?.message}
          {...register('email')}
        />
        <TextField
          label="Password"
          type="password"
          autoComplete="current-password"
          error={formState.errors.password?.message}
          {...register('password')}
        />
        <Button type="submit" busy={formState.isSubmitting}>
          Sign in
        </Button>
      </form>
      <OAuthButtons />
      <div className="mt-4 flex justify-between text-sm">
        <Link to="/signup" className="text-indigo-700 underline">
          Create an account
        </Link>
        <Link to="/forgot-password" className="text-indigo-700 underline">
          Forgot password?
        </Link>
      </div>
    </AuthCard>
  );
}
