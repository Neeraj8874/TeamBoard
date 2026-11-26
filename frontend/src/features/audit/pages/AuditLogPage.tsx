import { useOrgId } from '@/shared/auth/permissions';
import { Card, PageHeader } from '@/shared/components/Layout';
import { auditApi } from '../api';
import { AuditLog } from '../components/AuditLog';

export function AuditLogPage() {
  const orgId = useOrgId();
  return (
    <>
      <PageHeader title="Audit log" />
      <Card>
        <AuditLog
          queryKey={['orgs', orgId, 'audit']}
          load={(filters, page) => auditApi.org(orgId, filters, page)}
        />
      </Card>
    </>
  );
}
