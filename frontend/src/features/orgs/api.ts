import { api } from '@/shared/api/http';
import type { Api, Page } from '@/shared/api/types';

export type MyOrganization = Api<'MyOrganizationResponse'>;
export type Organization = Api<'OrganizationResponse'>;
export type Member = Api<'MemberResponse'>;

export const orgKeys = {
  mine: ['orgs', 'mine'] as const,
  one: (orgId: string) => ['orgs', orgId] as const,
  members: (orgId: string) => ['orgs', orgId, 'members'] as const,
};

export const orgApi = {
  /** The caller's orgs; 100 is the API's maximum page size and plenty for a switcher. */
  listMine: () => api<Page<MyOrganization>>('GET', '/api/orgs', { query: { size: 100 } }),
  create: (name: string) => api<Organization>('POST', '/api/orgs', { body: { name } }),
  get: (orgId: string) => api<Organization>('GET', `/api/orgs/${orgId}`),
  rename: (orgId: string, name: string) =>
    api<Organization>('PATCH', `/api/orgs/${orgId}`, { body: { name } }),
  remove: (orgId: string) => api<undefined>('DELETE', `/api/orgs/${orgId}`),
  transfer: (orgId: string, newOwnerId: string) =>
    api<Organization>('POST', `/api/orgs/${orgId}/ownership-transfer`, { body: { newOwnerId } }),
  members: (orgId: string) =>
    api<Page<Member>>('GET', `/api/orgs/${orgId}/members`, { query: { size: 100 } }),
};
