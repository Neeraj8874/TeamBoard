import { api } from '@/shared/api/http';
import type { Api, Page } from '@/shared/api/types';

export type Member = Api<'MemberResponse'>;
export type Invitation = Api<'InvitationResponse'>;
export type AssignableRole = 'ADMIN' | 'MEMBER' | 'VIEWER';

export const memberKeys = {
  members: (orgId: string, page: number) => ['orgs', orgId, 'members', page] as const,
  invitations: (orgId: string, page: number) => ['orgs', orgId, 'invitations', page] as const,
};

export const memberApi = {
  list: (orgId: string, page: number) =>
    api<Page<Member>>('GET', `/api/orgs/${orgId}/members`, { query: { page } }),
  changeRole: (orgId: string, userId: string, role: AssignableRole) =>
    api<Member>('PATCH', `/api/orgs/${orgId}/members/${userId}`, { body: { role } }),
  remove: (orgId: string, userId: string) =>
    api<undefined>('DELETE', `/api/orgs/${orgId}/members/${userId}`),
  invitations: (orgId: string, page: number) =>
    api<Page<Invitation>>('GET', `/api/orgs/${orgId}/invitations`, { query: { page } }),
  invite: (orgId: string, email: string, role: AssignableRole) =>
    api<Invitation>('POST', `/api/orgs/${orgId}/invitations`, { body: { email, role } }),
  revoke: (orgId: string, invitationId: string) =>
    api<undefined>('DELETE', `/api/orgs/${orgId}/invitations/${invitationId}`),
  accept: (token: string) =>
    api<Api<'AcceptedInvitationResponse'>>('POST', '/api/invitations/accept', { body: { token } }),
};
