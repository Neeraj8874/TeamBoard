import { useLocation, useNavigate } from 'react-router';
import { useAuth } from '@/shared/auth/AuthContext';
import { isLinkRequired, isMfaChallenge, type LinkRequired, type SignInResult } from './api';

export interface RedirectState {
  from?: { pathname: string; search?: string; hash?: string };
}

/** Where to go after signing in: back to the page that required it, else the org list. */
export function useReturnPath(): string {
  const state = useLocation().state as RedirectState | null;
  const from = state?.from;
  return from ? `${from.pathname}${from.search ?? ''}${from.hash ?? ''}` : '/';
}

/**
 * Handles any sign-in step's answer: tokens complete the sign-in; an MFA challenge continues on
 * the MFA page (the challenge token stays in router memory, never in the URL); a pending OAuth
 * link is returned to the caller to ask for the password.
 */
export function useSignInResult() {
  const { completeSignIn } = useAuth();
  const navigate = useNavigate();
  const returnPath = useReturnPath();
  return async (result: SignInResult): Promise<LinkRequired | null> => {
    if (isLinkRequired(result)) {
      return result;
    }
    if (isMfaChallenge(result)) {
      await navigate('/mfa', { state: { mfaToken: result.mfaToken, returnPath } });
      return null;
    }
    await completeSignIn(result);
    await navigate(returnPath, { replace: true });
    return null;
  };
}
