import { api } from '@/shared/api/http';
import type { Api, Page } from '@/shared/api/types';

export type Project = Api<'ProjectResponse'>;
export type ProjectInput = Api<'ProjectRequest'>;

export const projectKeys = {
  list: (orgId: string, page: number) => ['orgs', orgId, 'projects', page] as const,
};

export const projectApi = {
  list: (orgId: string, page: number) =>
    api<Page<Project>>('GET', `/api/orgs/${orgId}/projects`, { query: { page } }),
  create: (orgId: string, body: ProjectInput) =>
    api<Project>('POST', `/api/orgs/${orgId}/projects`, { body }),
  update: (orgId: string, projectId: string, body: ProjectInput) =>
    api<Project>('PATCH', `/api/orgs/${orgId}/projects/${projectId}`, { body }),
  remove: (orgId: string, projectId: string) =>
    api<undefined>('DELETE', `/api/orgs/${orgId}/projects/${projectId}`),
};
