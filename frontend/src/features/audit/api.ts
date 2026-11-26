import { api } from '@/shared/api/http';
import type { Api, Page } from '@/shared/api/types';

export type AuditEntry = Api<'AuditEntryResponse'>;

export interface AuditFilters {
  action?: string;
  actorUserId?: string;
  resourceType?: string;
  from?: string;
  to?: string;
  /** Platform view only: one org's entries instead of platform entries. */
  orgId?: string;
}

export const auditApi = {
  org: (orgId: string, filters: AuditFilters, page: number) =>
    api<Page<AuditEntry>>('GET', `/api/orgs/${orgId}/audit-log`, { query: { ...filters, page } }),
  platform: (filters: AuditFilters, page: number) =>
    api<Page<AuditEntry>>('GET', '/api/admin/audit-log', { query: { ...filters, page } }),
};
