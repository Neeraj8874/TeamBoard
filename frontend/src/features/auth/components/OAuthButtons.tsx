import { useQuery } from '@tanstack/react-query';
import { authApi } from '../api';

const LABELS: Record<string, string> = { google: 'Google', github: 'GitHub' };

/** One button per configured provider; nothing at all when OAuth is not configured. */
export function OAuthButtons() {
  const { data } = useQuery({
    queryKey: ['oauth-providers'],
    queryFn: authApi.oauthProviders,
    staleTime: Infinity,
  });
  const providers = data?.providers ?? [];
  if (providers.length === 0) {
    return null;
  }
  return (
    <div className="mt-4 flex flex-col gap-2 border-t border-slate-200 pt-4">
      {providers.map((provider) => (
        // A full-page navigation: the provider round trip happens on the API's OAuth chain.
        <a
          key={provider}
          href={`/oauth2/authorization/${encodeURIComponent(provider)}`}
          className="rounded-md border border-slate-300 px-3 py-2 text-center text-sm font-medium hover:bg-slate-100"
        >
          Continue with {LABELS[provider] ?? provider}
        </a>
      ))}
    </div>
  );
}
