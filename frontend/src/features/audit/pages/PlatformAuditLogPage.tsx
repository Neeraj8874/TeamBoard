import { Card, PageHeader } from '@/shared/components/Layout';
import { auditApi } from '../api';
import { AuditLog } from '../components/AuditLog';

/** Super-admin view: platform entries (sign-ins, impersonations, account changes) or one org's. */
export function PlatformAuditLogPage() {
  return (
    <>
      <PageHeader title="Platform audit log" />
      <Card>
        <AuditLog queryKey={['admin', 'audit']} load={auditApi.platform} withOrgFilter />
      </Card>
    </>
  );
}
