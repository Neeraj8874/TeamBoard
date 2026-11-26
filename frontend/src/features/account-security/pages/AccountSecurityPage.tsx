import { useAuth } from '@/shared/auth/AuthContext';
import { Alert } from '@/shared/components/Alert';
import { Card, PageHeader } from '@/shared/components/Layout';
import { ChangeEmailForm, ChangePasswordForm } from '../components/CredentialForms';
import { LinkedAccounts } from '../components/LinkedAccounts';
import { MfaSettings } from '../components/MfaSettings';
import { Sessions } from '../components/Sessions';

export function AccountSecurityPage() {
  const { user, isImpersonating } = useAuth();
  if (!user) {
    return null;
  }
  if (isImpersonating) {
    // The server refuses every one of these endpoints to an impersonator (ADR-0022).
    return (
      <>
        <PageHeader title="Account security" />
        <Alert tone="warning">
          Security settings are not available while impersonating a user.
        </Alert>
      </>
    );
  }
  return (
    <>
      <PageHeader title="Account security" />
      <div className="grid gap-6 lg:grid-cols-2">
        <Card title={user.hasPassword ? 'Password' : 'Set a password'}>
          <ChangePasswordForm />
        </Card>
        <Card title="Email address">
          <ChangeEmailForm current={user.email} />
        </Card>
        <Card title="Two-factor sign-in">
          <MfaSettings />
        </Card>
        <Card title="Linked sign-in providers">
          <LinkedAccounts />
        </Card>
        <div className="lg:col-span-2">
          <Card title="Sessions">
            <Sessions />
          </Card>
        </div>
      </div>
    </>
  );
}
