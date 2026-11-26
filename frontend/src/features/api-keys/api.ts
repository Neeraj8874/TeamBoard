import { api } from '@/shared/api/http';
import type { Api, Page } from '@/shared/api/types';

export type ApiKey = Api<'ApiKeyResponse'>;
export type CreatedApiKey = Api<'CreatedApiKeyResponse'>;

/** Never grantable to a key, whoever creates it (ADR-0021); the server refuses them too. */
export const NON_DELEGABLE = ['apikey:manage', 'org:delete', 'org:transfer-ownership'];

export const apiKeyApi = {
  list: (orgId: string, page: number) =>
    api<Page<ApiKey>>('GET', `/api/orgs/${orgId}/api-keys`, { query: { page } }),
  create: (orgId: string, body: Api<'CreateApiKeyRequest'>) =>
    api<CreatedApiKey>('POST', `/api/orgs/${orgId}/api-keys`, { body }),
  revoke: (orgId: string, keyId: string) =>
    api<undefined>('DELETE', `/api/orgs/${orgId}/api-keys/${keyId}`),
};
