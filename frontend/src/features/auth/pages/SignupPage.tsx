import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link } from 'react-router';
import type { z } from 'zod';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { applyFieldErrors, FormError } from '@/shared/components/FormError';
import { AuthCard } from '@/shared/components/Layout';
import { TextField } from '@/shared/components/TextField';
import { authApi } from '../api';
import { PASSWORD_MIN_LENGTH, signupSchema } from '../schemas';

type Form = z.infer<typeof signupSchema>;

export function SignupPage() {
  const [sentTo, setSentTo] = useState<string | null>(null);
  const [failure, setFailure] = useState<unknown>(null);
  const { register, handleSubmit, formState, setError } = useForm<Form>({
    resolver: zodResolver(signupSchema),
  });

  const submit = handleSubmit(async (values) => {
    setFailure(null);
    try {
      await authApi.signup(values);
      setSentTo(values.email);
    } catch (error) {
      applyFieldErrors(error, setError);
      setFailure(error);
    }
  });

  if (sentTo) {
    // The same answer whether or not the address was already registered (no enumeration).
    return (
      <AuthCard title="Check your email">
        <Alert tone="success">
          If {sentTo} can be registered, a verification link is on its way. Follow it to activate
          your account.
        </Alert>
        <Link to="/login" className="mt-4 inline-block text-sm text-indigo-700 underline">
          Back to sign in
        </Link>
      </AuthCard>
    );
  }

  return (
    <AuthCard title="Create your account">
      <form onSubmit={(event) => void submit(event)} className="flex flex-col gap-3" noValidate>
        <FormError error={failure} />
        <TextField
          label="Name"
          autoComplete="name"
          error={formState.errors.name?.message}
          {...register('name')}
        />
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
          autoComplete="new-password"
          hint={`At least ${PASSWORD_MIN_LENGTH} characters; common passwords are refused.`}
          error={formState.errors.password?.message}
          {...register('password')}
        />
        <Button type="submit" busy={formState.isSubmitting}>
          Sign up
        </Button>
      </form>
      <Link to="/login" className="mt-4 inline-block text-sm text-indigo-700 underline">
        Already have an account? Sign in
      </Link>
    </AuthCard>
  );
}
