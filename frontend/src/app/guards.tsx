import { Navigate, Outlet, useLocation, useParams } from 'react-router';
import { useAuth } from '@/shared/auth/AuthContext';
import { OrgProvider, usePermissions } from '@/shared/auth/permissions';
import { Alert } from '@/shared/components/Alert';
import { Spinner } from '@/shared/components/Layout';
import { messageOf } from '@/shared/api/problem';

/** Signed-in users only; others go to sign-in and come back afterwards (hash included, for links). */
export function RequireAuth() {
  const { status, signedOut } = useAuth();
  const location = useLocation();
  if (status === 'loading') {
    return <Spinner label="Restoring your session" />;
  }
  if (status === 'anonymous') {
    // A lost session returns to this page after sign-in; a deliberate sign-out does not.
    return <Navigate to="/login" replace state={signedOut ? undefined : { from: location }} />;
  }
  return <Outlet />;
}

/** Super-admins only (the server checks the flag itself on every admin request). */
export function RequireSuperAdmin() {
  const { user } = useAuth();
  if (!user?.superAdmin) {
    return <Alert tone="error">This area is for platform administrators.</Alert>;
  }
  return <Outlet />;
}

/** Binds the org of the URL for `usePermission`/`<Can>`; a non-member sees the server's 404. */
export function OrgScope() {
  const { orgId = '' } = useParams();
  return (
    <OrgProvider orgId={orgId}>
      <OrgGate orgId={orgId} />
    </OrgProvider>
  );
}

function OrgGate({ orgId }: { orgId: string }) {
  const { isPending, error } = usePermissions(orgId);
  if (isPending) {
    return <Spinner />;
  }
  if (error) {
    return <Alert tone="error">{messageOf(error)}</Alert>;
  }
  return <Outlet />;
}
