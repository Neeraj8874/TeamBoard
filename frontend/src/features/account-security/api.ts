import { api } from '@/shared/api/http';
import type { Api, Page } from '@/shared/api/types';

export type Session = Api<'SessionResponse'>;

export const accountKeys = {
  mfa: ['account', 'mfa'] as const,
  sessions: ['account', 'sessions'] as const,
  linked: ['account', 'oauth-accounts'] as const,
};

export const accountApi = {
  changePassword: (newPassword: string) =>
    api<undefined>('PUT', '/api/users/me/password', { body: { newPassword } }),
  changeEmail: (newEmail: string) =>
    api<undefined>('POST', '/api/users/me/email-change', { body: { newEmail } }),
  mfaStatus: () => api<Api<'MfaStatusResponse'>>('GET', '/api/users/me/mfa'),
  startEnrollment: () => api<Api<'MfaEnrollmentResponse'>>('POST', '/api/users/me/mfa/enrollment'),
  confirmEnrollment: (code: string) =>
    api<Api<'BackupCodesResponse'>>('POST', '/api/users/me/mfa/enrollment/confirm', {
      body: { code },
    }),
  regenerateBackupCodes: () =>
    api<Api<'BackupCodesResponse'>>('POST', '/api/users/me/mfa/backup-codes'),
  disableMfa: () => api<undefined>('DELETE', '/api/users/me/mfa'),
  sessions: () => api<Page<Session>>('GET', '/api/sessions', { query: { size: 100 } }),
  revokeSession: (sessionId: string) => api<undefined>('DELETE', `/api/sessions/${sessionId}`),
  revokeAllSessions: () => api<undefined>('DELETE', '/api/sessions'),
  linkedAccounts: () => api<Api<'OAuthAccountResponse'>[]>('GET', '/api/users/me/oauth-accounts'),
  unlink: (provider: string) =>
    api<undefined>('DELETE', `/api/users/me/oauth-accounts/${encodeURIComponent(provider)}`),
};
