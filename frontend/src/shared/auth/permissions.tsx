import { useQuery } from '@tanstack/react-query';
import { createContext, useContext, type ReactNode } from 'react';
import { api } from '../api/http';
import type { Api } from '../api/types';

export type Permissions = Api<'PermissionsResponse'>;

const OrgContext = createContext<string | null>(null);

/** Makes `orgId` the org that {@link usePermission} and {@link Can} ask about. */
export function OrgProvider({ orgId, children }: { orgId: string; children: ReactNode }) {
  return <OrgContext.Provider value={orgId}>{children}</OrgContext.Provider>;
}

export function useOrgId(): string {
  const orgId = useContext(OrgContext);
  if (orgId === null) {
    throw new Error('useOrgId must be used inside <OrgProvider>');
  }
  return orgId;
}

export const permissionsKey = (orgId: string) => ['orgs', orgId, 'permissions'] as const;

/** The caller's role and effective permissions in an org, from `GET /api/orgs/{orgId}/me/permissions`. */
export function usePermissions(orgId: string) {
  return useQuery({
    queryKey: permissionsKey(orgId),
    queryFn: () => api<Permissions>('GET', `/api/orgs/${orgId}/me/permissions`),
    staleTime: 30_000,
  });
}

/**
 * Whether the caller holds `permission` (a code such as `task:delete`) in the current org. False
 * while loading. **A UI convenience only:** the server enforces every permission on every request.
 */
export function usePermission(permission: string): boolean {
  const { data } = usePermissions(useOrgId());
  return data?.permissions.includes(permission) ?? false;
}

interface CanProps {
  /** One permission code, or several meaning "any of". */
  permission: string | string[];
  children: ReactNode;
  /** Rendered instead when the permission is missing (default: nothing). */
  fallback?: ReactNode;
}

/** Renders `children` only if the caller holds the permission in the current org. */
export function Can({ permission, children, fallback = null }: CanProps) {
  const { data } = usePermissions(useOrgId());
  const wanted = Array.isArray(permission) ? permission : [permission];
  const allowed = wanted.some((code) => data?.permissions.includes(code) ?? false);
  return <>{allowed ? children : fallback}</>;
}
