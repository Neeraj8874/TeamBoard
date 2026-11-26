import { api } from '@/shared/api/http';
import type { Api, Page } from '@/shared/api/types';

export type AdminUser = Api<'AdminUserResponse'>;

export const adminApi = {
  users: (email: string, page: number) =>
    api<Page<AdminUser>>('GET', '/api/admin/users', { query: { email, page } }),
  impersonate: (userId: string, reason: string) =>
    api<Api<'ImpersonationResponse'>>('POST', `/api/admin/users/${userId}/impersonation`, {
      body: { reason },
    }),
};
