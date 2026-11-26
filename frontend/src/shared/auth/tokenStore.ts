/**
 * The access tokens, held **in memory only** (never localStorage, sessionStorage or a readable
 * cookie; an ESLint rule forbids those APIs). A page reload forgets them; the HttpOnly refresh
 * cookie then restores the session silently.
 *
 * Two slots: the signed-in user's own session, and, for a super-admin, an impersonation token that
 * takes precedence while it lasts. The impersonation token cannot be refreshed (ADR-0022).
 */
export interface Token {
  value: string;
  /** Epoch milliseconds. */
  expiresAt: number;
}

export interface TokenSnapshot {
  session: Token | null;
  impersonation: Token | null;
}

type Listener = () => void;

let snapshot: TokenSnapshot = { session: null, impersonation: null };
const listeners = new Set<Listener>();

function update(next: TokenSnapshot): void {
  snapshot = next;
  listeners.forEach((listener) => {
    listener();
  });
}

export const tokenStore = {
  /** The token to send: the impersonation token while impersonating, else the session's. */
  accessToken: (): string | null => {
    return (snapshot.impersonation ?? snapshot.session)?.value ?? null;
  },
  isImpersonating: (): boolean => {
    return snapshot.impersonation !== null;
  },
  snapshot: (): TokenSnapshot => {
    return snapshot;
  },
  setSession: (token: Token): void => {
    update({ ...snapshot, session: token });
  },
  /** Forgets everything, impersonation included. */
  clear: (): void => {
    update({ session: null, impersonation: null });
  },
  startImpersonation: (token: Token): void => {
    update({ ...snapshot, impersonation: token });
  },
  endImpersonation: (): void => {
    update({ ...snapshot, impersonation: null });
  },
  subscribe: (listener: Listener): (() => void) => {
    listeners.add(listener);
    return () => listeners.delete(listener);
  },
};

/** `expiresIn` seconds from now, as an absolute epoch-millisecond instant. */
export function expiresInSeconds(seconds: number): number {
  return Date.now() + seconds * 1000;
}
