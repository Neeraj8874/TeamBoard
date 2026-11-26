import { api, csrfHeaders } from '@/shared/api/http';
import type { Api } from '@/shared/api/types';

export type AccessToken = Api<'AccessTokenResponse'>;
export type MfaChallenge = Api<'MfaChallengeResponse'>;
export type LinkRequired = Api<'LinkRequiredResponse'>;
/** What a sign-in step can answer: tokens, a second-factor challenge, or (OAuth) a pending link. */
export type SignInResult = AccessToken | MfaChallenge | LinkRequired;

export const isMfaChallenge = (result: SignInResult): result is MfaChallenge =>
  'mfaToken' in result;
export const isLinkRequired = (result: SignInResult): result is LinkRequired =>
  'linkToken' in result;

const publicCall = { authenticated: false } as const;

export const authApi = {
  login: (body: Api<'LoginRequest'>) =>
    api<SignInResult>('POST', '/api/auth/login', { ...publicCall, body }),
  verifyMfa: (body: Api<'MfaVerifyRequest'>) =>
    api<AccessToken>('POST', '/api/auth/mfa/verify', { ...publicCall, body }),
  signup: (body: Api<'SignupRequest'>) =>
    api<undefined>('POST', '/api/auth/signup', { ...publicCall, body }),
  verifyEmail: (token: string) =>
    api<undefined>('POST', '/api/auth/verify-email', { ...publicCall, body: { token } }),
  resendVerification: (email: string) =>
    api<undefined>('POST', '/api/auth/verify-email/resend', { ...publicCall, body: { email } }),
  forgotPassword: (email: string) =>
    api<undefined>('POST', '/api/auth/password/forgot', { ...publicCall, body: { email } }),
  resetPassword: (body: Api<'ResetPasswordRequest'>) =>
    api<undefined>('POST', '/api/auth/password/reset', { ...publicCall, body }),
  confirmEmailChange: (token: string) =>
    api<undefined>('POST', '/api/auth/email-change/confirm', { ...publicCall, body: { token } }),
  oauthProviders: () =>
    api<Api<'OAuthProvidersResponse'>>('GET', '/api/auth/oauth/providers', publicCall),
  /** The handoff cookie is cookie-authenticated, so this call needs the CSRF token too. */
  oauthExchange: async (code: string) =>
    api<SignInResult>('POST', '/api/auth/oauth/exchange', {
      ...publicCall,
      body: { code },
      headers: await csrfHeaders(),
    }),
  oauthLink: (body: Api<'OAuthLinkRequest'>) =>
    api<SignInResult>('POST', '/api/auth/oauth/link', { ...publicCall, body }),
};
