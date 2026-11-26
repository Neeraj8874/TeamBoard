import { NavLink, Outlet, useNavigate, useParams } from 'react-router';
import { OrgSwitcher } from '@/features/orgs/components/OrgSwitcher';
import { useAuth } from '@/shared/auth/AuthContext';
import { Button } from '@/shared/components/Button';
import { ImpersonationBanner } from './ImpersonationBanner';

const linkClass = ({ isActive }: { isActive: boolean }) =>
  `rounded px-2 py-1 text-sm ${isActive ? 'bg-indigo-100 font-medium text-indigo-900' : 'text-slate-700 hover:bg-slate-100'}`;

/** Org navigation; links are hidden by permission in the pages themselves (the server enforces). */
function OrgNav({ orgId }: { orgId: string }) {
  const base = `/orgs/${orgId}`;
  return (
    <nav aria-label="Organization" className="flex flex-wrap gap-1">
      <NavLink to={base} end className={linkClass}>
        Projects
      </NavLink>
      <NavLink to={`${base}/members`} className={linkClass}>
        Members
      </NavLink>
      <NavLink to={`${base}/roles`} className={linkClass}>
        Roles
      </NavLink>
      <NavLink to={`${base}/api-keys`} className={linkClass}>
        API keys
      </NavLink>
      <NavLink to={`${base}/audit`} className={linkClass}>
        Audit log
      </NavLink>
      <NavLink to={`${base}/settings`} className={linkClass}>
        Settings
      </NavLink>
    </nav>
  );
}

export function AppLayout() {
  const { user, signOut, isImpersonating } = useAuth();
  const { orgId } = useParams();
  const navigate = useNavigate();
  return (
    <>
      <a
        href="#main"
        className="sr-only focus:not-sr-only focus:absolute focus:left-2 focus:top-2 focus:bg-white focus:p-2"
      >
        Skip to content
      </a>
      <ImpersonationBanner />
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-4 px-4 py-3">
          <NavLink to="/" className="text-lg font-bold text-indigo-700">
            TeamBoard
          </NavLink>
          <OrgSwitcher currentOrgId={orgId} />
          <nav aria-label="Account" className="ml-auto flex items-center gap-1">
            {user?.superAdmin && !isImpersonating ? (
              <>
                <NavLink to="/admin" end className={linkClass}>
                  Admin
                </NavLink>
                <NavLink to="/admin/audit" className={linkClass}>
                  Platform audit
                </NavLink>
              </>
            ) : null}
            <NavLink to="/account" className={linkClass}>
              {user?.name ?? 'Account'}
            </NavLink>
            {!isImpersonating ? (
              <Button
                variant="secondary"
                onClick={() =>
                  void (async () => {
                    await signOut();
                    await navigate('/login');
                  })()
                }
              >
                Sign out
              </Button>
            ) : null}
          </nav>
        </div>
        {orgId ? (
          <div className="mx-auto max-w-6xl px-4 pb-2">
            <OrgNav orgId={orgId} />
          </div>
        ) : null}
      </header>
      <main id="main" className="mx-auto max-w-6xl px-4 py-6">
        <Outlet />
      </main>
    </>
  );
}
