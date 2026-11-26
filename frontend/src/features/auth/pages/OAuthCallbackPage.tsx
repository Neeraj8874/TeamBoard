import { zodResolver } from '@hookform/resolvers/zod';
import { useEffect, useRef, useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useSearchParams } from 'react-router';
import type { z } from 'zod';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { AuthCard, Spinner } from '@/shared/components/Layout';
import { TextField } from '@/shared/components/TextField';
import { authApi, type LinkRequired } from '../api';
import { linkSchema } from '../schemas';
import { useSignInResult } from '../useSignIn';

const ERRORS: Record<string, string> = {
  'oauth-cancelled': 'Sign-in was cancelled.',
  'oauth-email-not-verified':
    'The provider has not verified your email address, so it cannot be used to sign in.',
  'oauth-account-unavailable': 'This account cannot sign in right now.',
};

type Form = z.infer<typeof linkSchema>;

/**
 * Landing page after the provider round trip: exchanges the one-time `?code=` (bound to this
 * browser by an HttpOnly cookie) for tokens. The code is removed from the URL straight away.
 */
export function OAuthCallbackPage() {
  const [params] = useSearchParams();
  const handleResult = useSignInResult();
  const [pendingLink, setPendingLink] = useState<LinkRequired | null>(null);
  const [failure, setFailure] = useState<unknown>(null);
  const exchanged = useRef(false);
  const code = params.get('code');
  const providerError = params.get('error');
  const { register, handleSubmit, formState } = useForm<Form>({
    resolver: zodResolver(linkSchema),
  });

  useEffect(() => {
    window.history.replaceState(window.history.state, '', window.location.pathname);
    if (!code || exchanged.current) {
      return;
    }
    exchanged.current = true; // The code is single-use: never send it twice (StrictMode runs effects twice).
    void (async () => {
      try {
        setPendingLink(await handleResult(await authApi.oauthExchange(code)));
      } catch (error) {
        setFailure(error);
      }
    })();
  }, [code, handleResult]);

  const link = handleSubmit(async ({ password }) => {
    if (!pendingLink) {
      return;
    }
    setFailure(null);
    try {
      setPendingLink(
        await handleResult(await authApi.oauthLink({ linkToken: pendingLink.linkToken, password })),
      );
    } catch (error) {
      setFailure(error);
    }
  });

  if (providerError) {
    return (
      <AuthCard title="Sign-in failed">
        <Alert tone="error">{ERRORS[providerError] ?? 'Sign-in with the provider failed.'}</Alert>
        <Link to="/login" className="mt-4 inline-block text-sm text-indigo-700 underline">
          Back to sign in
        </Link>
      </AuthCard>
    );
  }

  if (pendingLink) {
    return (
      <AuthCard title="Link your account">
        <form onSubmit={(event) => void link(event)} className="flex flex-col gap-3" noValidate>
          <p className="text-sm text-slate-600">
            A TeamBoard account already uses this email address. Enter its password to link your{' '}
            {pendingLink.provider} sign-in to it. Accounts are never linked without this
            confirmation.
          </p>
          <FormError error={failure} />
          <TextField
            label="TeamBoard password"
            type="password"
            autoComplete="current-password"
            error={formState.errors.password?.message}
            {...register('password')}
          />
          <Button type="submit" busy={formState.isSubmitting}>
            Link and sign in
          </Button>
        </form>
      </AuthCard>
    );
  }

  return (
    <AuthCard title="Signing you in">
      {failure ? <FormError error={failure} /> : <Spinner label="Completing sign-in" />}
      {failure || !code ? (
        <Link to="/login" className="mt-4 inline-block text-sm text-indigo-700 underline">
          Back to sign in
        </Link>
      ) : null}
    </AuthCard>
  );
}
