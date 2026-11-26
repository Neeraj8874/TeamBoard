import { useMutation } from '@tanstack/react-query';
import { useEffect, type ReactNode } from 'react';
import { Link } from 'react-router';
import { messageOf } from '@/shared/api/problem';
import { Alert } from '@/shared/components/Alert';
import { AuthCard, Spinner } from '@/shared/components/Layout';
import { useFragmentToken } from '@/shared/hooks/useFragmentToken';

interface TokenLinkPageProps {
  title: string;
  action: (token: string) => Promise<unknown>;
  success: ReactNode;
}

/** A page opened from an emailed `…#token=` link that submits the token once. */
export function TokenLinkPage({ title, action, success }: TokenLinkPageProps) {
  const token = useFragmentToken();
  const { mutate, status, error } = useMutation({ mutationFn: action });

  useEffect(() => {
    if (token) {
      mutate(token);
    }
  }, [token, mutate]);

  return (
    <AuthCard title={title}>
      {!token ? (
        <Alert tone="error">This link is incomplete. Open it again from your email.</Alert>
      ) : null}
      {status === 'pending' ? <Spinner label="Checking the link" /> : null}
      {status === 'success' ? <Alert tone="success">{success}</Alert> : null}
      {status === 'error' ? <Alert tone="error">{messageOf(error)}</Alert> : null}
      <Link to="/login" className="mt-4 inline-block text-sm text-indigo-700 underline">
        Go to sign in
      </Link>
    </AuthCard>
  );
}
