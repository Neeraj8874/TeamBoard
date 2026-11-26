import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';
import { Link } from 'react-router';
import { messageOf } from '@/shared/api/problem';
import { useAuth } from '@/shared/auth/AuthContext';
import { Alert } from '@/shared/components/Alert';
import { AuthCard, Spinner } from '@/shared/components/Layout';
import { useFragmentToken } from '@/shared/hooks/useFragmentToken';
import { memberApi } from '../api';

/** Opened from the invitation email (`#token=`); requires being signed in with the invited address. */
export function AcceptInvitationPage() {
  const { user } = useAuth();
  const token = useFragmentToken();
  const queryClient = useQueryClient();
  const accept = useMutation({
    mutationFn: memberApi.accept,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['orgs'] }),
  });
  const { mutate } = accept;

  useEffect(() => {
    if (token) {
      mutate(token);
    }
  }, [token, mutate]);

  return (
    <AuthCard title="Join an organization">
      {!token ? (
        <Alert tone="error">This link is incomplete. Open it again from your email.</Alert>
      ) : null}
      {accept.isPending ? <Spinner label="Accepting the invitation" /> : null}
      {accept.isError ? (
        <Alert tone="error">
          {messageOf(accept.error)} You are signed in as {user?.email}.
        </Alert>
      ) : null}
      {accept.data ? (
        <>
          <Alert tone="success">You joined as {accept.data.role.toLowerCase()}.</Alert>
          <Link
            to={`/orgs/${accept.data.orgId}`}
            className="mt-4 inline-block text-sm text-indigo-700 underline"
          >
            Open the organization
          </Link>
        </>
      ) : null}
    </AuthCard>
  );
}
