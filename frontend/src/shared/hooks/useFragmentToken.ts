import { useEffect, useState } from 'react';

/**
 * The `#token=…` of an emailed link. The token is read once and then removed from the address bar,
 * so it stays out of the history and out of any Referer. (A fragment never reaches a server.)
 */
export function useFragmentToken(): string | null {
  const [token] = useState(() => new URLSearchParams(window.location.hash.slice(1)).get('token'));
  useEffect(() => {
    if (window.location.hash) {
      window.history.replaceState(
        window.history.state,
        '',
        window.location.pathname + window.location.search,
      );
    }
  }, []);
  return token;
}
