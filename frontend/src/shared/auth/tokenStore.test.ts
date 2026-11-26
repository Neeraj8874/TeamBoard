import { afterEach, describe, expect, it, vi } from 'vitest';
import { tokenStore } from './tokenStore';

describe('tokenStore', () => {
  afterEach(() => tokenStore.clear());

  it('shouldKeepTokensInMemoryOnly_neverInBrowserStorage', () => {
    const setItem = vi.spyOn(Storage.prototype, 'setItem');

    tokenStore.setSession({ value: 'session-token', expiresAt: Date.now() + 60_000 });
    tokenStore.startImpersonation({ value: 'impersonation-token', expiresAt: Date.now() + 60_000 });

    expect(setItem).not.toHaveBeenCalled();
    expect(window.localStorage).toHaveLength(0);
    expect(window.sessionStorage).toHaveLength(0);
    expect(document.cookie).not.toContain('token');
  });

  it('shouldPreferTheImpersonationToken_untilItEnds', () => {
    tokenStore.setSession({ value: 'session-token', expiresAt: Date.now() + 60_000 });
    tokenStore.startImpersonation({ value: 'impersonation-token', expiresAt: Date.now() + 60_000 });
    expect(tokenStore.accessToken()).toBe('impersonation-token');
    expect(tokenStore.isImpersonating()).toBe(true);

    tokenStore.endImpersonation();

    expect(tokenStore.accessToken()).toBe('session-token');
  });

  it('shouldNotifySubscribers_andForgetEverythingOnClear', () => {
    const listener = vi.fn();
    const unsubscribe = tokenStore.subscribe(listener);
    tokenStore.setSession({ value: 'a', expiresAt: 1 });

    tokenStore.clear();

    expect(listener).toHaveBeenCalledTimes(2);
    expect(tokenStore.accessToken()).toBeNull();
    unsubscribe();
  });
});
