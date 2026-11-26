import { createBrowserRouter } from 'react-router';
import { ApiKeysPage } from '@/features/api-keys/pages/ApiKeysPage';
import { AccountSecurityPage } from '@/features/account-security/pages/AccountSecurityPage';
import { AdminUsersPage } from '@/features/admin/pages/AdminUsersPage';
import { AuditLogPage } from '@/features/audit/pages/AuditLogPage';
import { PlatformAuditLogPage } from '@/features/audit/pages/PlatformAuditLogPage';
import { ConfirmEmailChangePage } from '@/features/auth/pages/ConfirmEmailChangePage';
import { ForgotPasswordPage } from '@/features/auth/pages/ForgotPasswordPage';
import { LoginPage } from '@/features/auth/pages/LoginPage';
import { MfaChallengePage } from '@/features/auth/pages/MfaChallengePage';
import { OAuthCallbackPage } from '@/features/auth/pages/OAuthCallbackPage';
import { ResetPasswordPage } from '@/features/auth/pages/ResetPasswordPage';
import { SignupPage } from '@/features/auth/pages/SignupPage';
import { VerifyEmailPage } from '@/features/auth/pages/VerifyEmailPage';
import { AcceptInvitationPage } from '@/features/members/pages/AcceptInvitationPage';
import { MembersPage } from '@/features/members/pages/MembersPage';
import { OrgListPage } from '@/features/orgs/pages/OrgListPage';
import { OrgSettingsPage } from '@/features/orgs/pages/OrgSettingsPage';
import { RolesOverviewPage } from '@/features/orgs/pages/RolesOverviewPage';
import { ProjectsPage } from '@/features/projects/pages/ProjectsPage';
import { BoardPage } from '@/features/tasks/pages/BoardPage';
import { TaskDetailPage } from '@/features/tasks/pages/TaskDetailPage';
import { AppLayout } from './AppLayout';
import { OrgScope, RequireAuth, RequireSuperAdmin } from './guards';
import { NotFoundPage } from './NotFoundPage';

/** Every page of the spec. Public pages first; everything else requires a session. */
export const router = createBrowserRouter([
  { path: '/login', element: <LoginPage /> },
  { path: '/signup', element: <SignupPage /> },
  { path: '/mfa', element: <MfaChallengePage /> },
  { path: '/verify-email', element: <VerifyEmailPage /> },
  { path: '/forgot-password', element: <ForgotPasswordPage /> },
  { path: '/reset-password', element: <ResetPasswordPage /> },
  { path: '/oauth/callback', element: <OAuthCallbackPage /> },
  { path: '/confirm-email-change', element: <ConfirmEmailChangePage /> },
  {
    element: <RequireAuth />,
    children: [
      { path: '/invitations/accept', element: <AcceptInvitationPage /> },
      {
        element: <AppLayout />,
        children: [
          { path: '/', element: <OrgListPage /> },
          { path: '/account', element: <AccountSecurityPage /> },
          {
            path: '/orgs/:orgId',
            element: <OrgScope />,
            children: [
              { index: true, element: <ProjectsPage /> },
              { path: 'projects/:projectId', element: <BoardPage /> },
              { path: 'tasks/:taskId', element: <TaskDetailPage /> },
              { path: 'members', element: <MembersPage /> },
              { path: 'roles', element: <RolesOverviewPage /> },
              { path: 'api-keys', element: <ApiKeysPage /> },
              { path: 'audit', element: <AuditLogPage /> },
              { path: 'settings', element: <OrgSettingsPage /> },
            ],
          },
          {
            path: '/admin',
            element: <RequireSuperAdmin />,
            children: [
              { index: true, element: <AdminUsersPage /> },
              { path: 'audit', element: <PlatformAuditLogPage /> },
            ],
          },
          { path: '*', element: <NotFoundPage /> },
        ],
      },
    ],
  },
]);
