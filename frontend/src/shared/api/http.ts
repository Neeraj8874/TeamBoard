import { expiresInSeconds, tokenStore } from '../auth/tokenStore';
import { ApiError, toApiError } from './problem';

type Method = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
type QueryValue = string | number | boolean | null | undefined;

export interface RequestOptions {
  body?: unknown;
  query?: Record<string, QueryValue>;
  /** Extra headers (e.g. `X-XSRF-TOKEN` for the cookie-authenticated auth endpoints). */
  headers?: Record<string, string>;
  /** Send the access token and refresh on 401 (default). False for the public auth endpoints. */
  authenticated?: boolean;
}

interface TokenResponse {
  accessToken: string;
  expiresIn: number;
}

/** Refresh this long before expiry, so a token never lapses mid-request. */
const REFRESH_MARGIN_SECONDS = 60;

let refreshInFlight: Promise<boolean> | null = null;
let refreshTimer: ReturnType<typeof setTimeout> | undefined;
let onSessionLost: (reason: 'expired' | 'impersonation-ended') => void = () => undefined;

/** Called when the session cannot be recovered (the app shell sends the user to sign in). */
export function setSessionLostHandler(handler: typeof onSessionLost): void {
  onSessionLost = handler;
}

/** Always resolved against the SPA's own origin: credentials never go anywhere else. */
function url(path: string, query?: Record<string, QueryValue>): string {
  const target = new URL(path, window.location.origin);
  Object.entries(query ?? {}).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      target.searchParams.append(key, String(value));
    }
  });
  return target.toString();
}

function send(method: Method, path: string, options: RequestOptions): Promise<Response> {
  const headers: Record<string, string> = { Accept: 'application/json', ...options.headers };
  const token = options.authenticated === false ? null : tokenStore.accessToken();
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  return fetch(url(path, options.query), {
    method,
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
    // Same-origin only: the refresh cookie must never be sent anywhere else.
    credentials: 'same-origin',
    redirect: 'error',
  });
}

async function parse<T>(response: Response): Promise<T> {
  if (response.status === 204 || response.status === 202) {
    return undefined as T;
  }
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** A fresh CSRF token for the cookie-authenticated endpoints (refresh, OAuth exchange). */
export async function csrfHeaders(): Promise<Record<string, string>> {
  const response = await send('GET', '/api/auth/csrf', { authenticated: false });
  if (!response.ok) {
    throw await toApiError(response);
  }
  const csrf = (await response.json()) as { headerName: string; token: string };
  return { [csrf.headerName]: csrf.token };
}

/** Stores a newly issued session token and schedules its silent refresh. */
export function acceptSessionToken(response: TokenResponse): void {
  tokenStore.setSession({
    value: response.accessToken,
    expiresAt: expiresInSeconds(response.expiresIn),
  });
  clearTimeout(refreshTimer);
  const delay = Math.max(response.expiresIn - REFRESH_MARGIN_SECONDS, 5) * 1000;
  refreshTimer = setTimeout(() => void refreshSession(), delay);
}

/** Forgets every token and the refresh schedule (sign-out, or a session that cannot recover). */
export function forgetSession(): void {
  clearTimeout(refreshTimer);
  tokenStore.clear();
}

/**
 * Uses the HttpOnly refresh cookie to get a new access token. **Single-flight:** concurrent callers
 * (several requests failing with 401 at once, the timer, app start-up) share one request, because
 * the server rotates the refresh token and would treat a second, parallel use as token reuse.
 */
export function refreshSession(): Promise<boolean> {
  refreshInFlight ??= (async () => {
    try {
      const response = await send('POST', '/api/auth/refresh', {
        authenticated: false,
        headers: await csrfHeaders(),
      });
      if (!response.ok) {
        forgetSession();
        return false;
      }
      acceptSessionToken(await parse<TokenResponse>(response));
      return true;
    } catch {
      forgetSession();
      return false;
    } finally {
      refreshInFlight = null;
    }
  })();
  return refreshInFlight;
}

/**
 * Calls the API. On a 401 with the user's own session: refresh once (shared with every other
 * caller), retry once, and otherwise report the session lost. On a 401 while impersonating, the
 * impersonation has ended or expired: it is dropped, never "refreshed" into the admin's identity.
 */
export async function api<T>(
  method: Method,
  path: string,
  options: RequestOptions = {},
): Promise<T> {
  const usedImpersonation = tokenStore.isImpersonating();
  let response = await send(method, path, options);
  if (response.status === 401 && options.authenticated !== false) {
    if (usedImpersonation) {
      tokenStore.endImpersonation();
      onSessionLost('impersonation-ended');
      throw await toApiError(response);
    }
    if (await refreshSession()) {
      response = await send(method, path, options);
    }
    if (response.status === 401) {
      forgetSession();
      onSessionLost('expired');
    }
  }
  if (!response.ok) {
    throw await toApiError(response);
  }
  return parse<T>(response);
}

export { ApiError };
