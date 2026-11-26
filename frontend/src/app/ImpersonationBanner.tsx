import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router';
import { api } from '@/shared/api/http';
import type { Api } from '@/shared/api/types';
import { useAuth } from '@/shared/auth/AuthContext';
import { Button } from '@/shared/components/Button';
import { formatTime } from '@/shared/utils/format';

/** Persistent, unmissable notice while a super-admin acts as someone else (spec + ADR-0022). */
export function ImpersonationBanner() {
  const { isImpersonating, stopImpersonation } = useAuth();
  const navigate = useNavigate();
  const { data } = useQuery({
    queryKey: ['impersonation', 'current'],
    queryFn: () => api<Api<'CurrentImpersonationResponse'>>('GET', '/api/impersonation/current'),
    enabled: isImpersonating,
  });
  if (!isImpersonating) {
    return null;
  }
  return (
    <div
      role="alert"
      className="sticky top-0 z-20 flex flex-wrap items-center justify-center gap-3 bg-amber-400 px-4 py-2 text-sm font-medium text-amber-950"
    >
      <span>
        You are impersonating <strong>{data?.userEmail ?? 'a user'}</strong>
        {data ? ` as ${data.impersonatorEmail}, until ${formatTime(data.expiresAt)}` : ''}. Every
        action is audit-logged.
      </span>
      <Button
        variant="secondary"
        onClick={() =>
          void (async () => {
            await stopImpersonation();
            await navigate('/admin');
          })()
        }
      >
        Exit impersonation
      </Button>
    </div>
  );
}
