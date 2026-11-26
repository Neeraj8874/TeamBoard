import { useQueryClient } from '@tanstack/react-query';
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  useSyncExternalStore,
  type ReactNode,
} from 'react';
import {
  acceptSessionToken,
  api,
  forgetSession,
  refreshSession,
  setSessionLostHandler,
} from '../api/http';
import type { Api } from '../api/types';
import { expiresInSeconds, tokenStore } from './tokenStore';

export type CurrentUser = Api<'CurrentUserResponse'>;
type Status = 'loading' | 'authenticated' | 'anonymous';

interface AuthState {
  status: Status;
  /** The signed-in user; while impersonating, the impersonated user. */
  user: CurrentUser | null;
  isImpersonating: boolean;
  /**
   * True after a deliberate sign-out: the next sign-in starts from the home page instead of
   * returning to the previous user's last page.
   */
  signedOut: boolean;
  /** Stores tokens from login, MFA or OAuth, then loads the user. */
  completeSignIn: (tokens: { accessToken: string; expiresIn: number }) => Promise<void>;
  signOut: () => Promise<void>;
  reloadUser: () => Promise<void>;
  startImpersonation: (token: { accessToken: string; expiresAt: string }) => Promise<void>;
  stopImpersonation: () => Promise<void>;
}

const AuthContext = createContext<AuthState | null>(null);

function fetchCurrentUser(): Promise<CurrentUser> {
  return api<CurrentUser>('GET', '/api/users/me');
}

/**
 * Session state for the whole app. On start-up it tries a **silent refresh** with the HttpOnly
 * cookie; access tokens themselves live only in memory ({@link tokenStore}).
 *
 * Whenever the identity changes (sign-in, sign-out, impersonation start or end) the query cache
 * is cleared, so one identity's data is never shown to another.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [status, setStatus] = useState<Status>('loading');
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [signedOut, setSignedOut] = useState(false);
  const tokens = useSyncExternalStore(tokenStore.subscribe, tokenStore.snapshot);

  const loadUser = useCallback(async () => {
    try {
      setUser(await fetchCurrentUser());
      setStatus('authenticated');
    } catch {
      forgetSession();
      setUser(null);
      setStatus('anonymous');
    }
  }, []);

  useEffect(() => {
    const effect = { cancelled: false };
    void (async () => {
      const restored = await refreshSession();
      if (effect.cancelled) {
        return;
      }
      if (restored) {
        await loadUser();
      } else {
        setStatus('anonymous');
      }
    })();
    return () => {
      effect.cancelled = true;
    };
  }, [loadUser]);

  // The API client reports an ended impersonation (expired, or ended elsewhere): back to the admin.
  useEffect(() => {
    setSessionLostHandler((reason) => {
      if (reason === 'impersonation-ended') {
        queryClient.clear();
        void loadUser();
      }
    });
  }, [queryClient, loadUser]);

  // Tokens dropped elsewhere (failed refresh, revoked session): reflect it.
  useEffect(() => {
    if (tokens.session === null && status === 'authenticated') {
      queryClient.clear();
      setUser(null);
      setStatus('anonymous');
    }
  }, [tokens.session, status, queryClient]);

  const value = useMemo<AuthState>(
    () => ({
      status,
      user,
      isImpersonating: tokens.impersonation !== null,
      signedOut,
      completeSignIn: async (issued) => {
        queryClient.clear();
        setSignedOut(false);
        acceptSessionToken(issued);
        await loadUser();
      },
      signOut: async () => {
        try {
          await api('DELETE', '/api/sessions/current');
        } finally {
          forgetSession();
          queryClient.clear();
          setSignedOut(true);
          setUser(null);
          setStatus('anonymous');
        }
      },
      reloadUser: loadUser,
      startImpersonation: async (token) => {
        queryClient.clear();
        tokenStore.startImpersonation({
          value: token.accessToken,
          expiresAt: new Date(token.expiresAt).getTime() || expiresInSeconds(0),
        });
        await loadUser();
      },
      stopImpersonation: async () => {
        try {
          await api('DELETE', '/api/impersonation/current');
        } catch {
          // Already ended or expired: nothing left to revoke.
        } finally {
          tokenStore.endImpersonation();
          queryClient.clear();
          await loadUser();
        }
      },
    }),
    [status, user, signedOut, tokens.impersonation, queryClient, loadUser],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const context = useContext(AuthContext);
  if (context === null) {
    throw new Error('useAuth must be used inside <AuthProvider>');
  }
  return context;
}
