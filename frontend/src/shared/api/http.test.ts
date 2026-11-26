import { http, HttpResponse } from 'msw';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { csrf, problem, refreshFails } from '@/test/handlers';
import { server } from '@/test/server';
import { tokenStore } from '../auth/tokenStore';
import { api, forgetSession, refreshSession, setSessionLostHandler } from './http';
import { ApiError } from './problem';

/** A protected endpoint that accepts only `valid`. */
const protectedEndpoint = (valid: string) =>
  http.get('/api/data', ({ request }) =>
    request.headers.get('Authorization') === `Bearer ${valid}`
      ? HttpResponse.json({ ok: true })
      : problem(401, 'unauthenticated'),
  );

describe('api client', () => {
  afterEach(() => {
    forgetSession();
    setSessionLostHandler(() => undefined);
  });

  it('shouldSendTheAccessToken_asABearerHeader', async () => {
    tokenStore.setSession({ value: 'current', expiresAt: Date.now() + 60_000 });
    server.use(protectedEndpoint('current'));

    await expect(api('GET', '/api/data')).resolves.toEqual({ ok: true });
  });

  it('shouldRefreshOnce_forConcurrent401s_andRetryEveryRequest', async () => {
    tokenStore.setSession({ value: 'expired', expiresAt: Date.now() });
    let refreshes = 0;
    let csrfHeader: string | null = null;
    server.use(
      csrf,
      http.post('/api/auth/refresh', async ({ request }) => {
        refreshes += 1;
        csrfHeader = request.headers.get('X-XSRF-TOKEN');
        await new Promise((resolve) => setTimeout(resolve, 20));
        return HttpResponse.json({ accessToken: 'fresh', tokenType: 'Bearer', expiresIn: 900 });
      }),
      protectedEndpoint('fresh'),
    );

    const results = await Promise.all([
      api('GET', '/api/data'),
      api('GET', '/api/data'),
      api('GET', '/api/data'),
    ]);

    expect(results).toEqual([{ ok: true }, { ok: true }, { ok: true }]);
    expect(refreshes).toBe(1);
    expect(csrfHeader).toBe('csrf-token');
    expect(tokenStore.accessToken()).toBe('fresh');
  });

  it('shouldReportTheSessionLost_whenTheRefreshFails', async () => {
    tokenStore.setSession({ value: 'expired', expiresAt: Date.now() });
    const lost = vi.fn();
    setSessionLostHandler(lost);
    server.use(csrf, refreshFails, protectedEndpoint('never'));

    await expect(api('GET', '/api/data')).rejects.toMatchObject({
      status: 401,
      code: 'unauthenticated',
    });

    expect(lost).toHaveBeenCalledWith('expired');
    expect(tokenStore.accessToken()).toBeNull();
  });

  it('shouldDropAnEndedImpersonation_withoutRefreshingIntoTheAdmin', async () => {
    tokenStore.setSession({ value: 'admin', expiresAt: Date.now() + 60_000 });
    tokenStore.startImpersonation({ value: 'impersonation', expiresAt: Date.now() + 60_000 });
    const refresh = vi.fn();
    const lost = vi.fn();
    setSessionLostHandler(lost);
    server.use(
      http.post('/api/auth/refresh', () => {
        refresh();
        return HttpResponse.json({});
      }),
      protectedEndpoint('admin'),
    );

    await expect(api('GET', '/api/data')).rejects.toBeInstanceOf(ApiError);

    expect(refresh).not.toHaveBeenCalled();
    expect(lost).toHaveBeenCalledWith('impersonation-ended');
    expect(tokenStore.accessToken()).toBe('admin');
  });

  it('shouldNeverSendTheToken_toPublicEndpoints', async () => {
    tokenStore.setSession({ value: 'secret', expiresAt: Date.now() + 60_000 });
    let authorization: string | null = 'unset';
    server.use(
      http.post('/api/auth/login', ({ request }) => {
        authorization = request.headers.get('Authorization');
        return HttpResponse.json({});
      }),
    );

    await api('POST', '/api/auth/login', { authenticated: false, body: {} });

    expect(authorization).toBeNull();
  });

  it('shouldExposeTheProblemCode_andRetryAfter', async () => {
    server.use(
      http.get('/api/limited', () =>
        HttpResponse.json(
          { type: 'urn:teamboard:problem:rate-limited', status: 429, detail: 'Slow down' },
          { status: 429, headers: { 'Retry-After': '30' } },
        ),
      ),
    );

    const error = await api('GET', '/api/limited').catch((caught: unknown) => caught);

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ code: 'rate-limited', status: 429, retryAfterSeconds: 30 });
  });

  it('shouldShareOneRefresh_betweenStartupAndARequest', async () => {
    let refreshes = 0;
    server.use(
      csrf,
      http.post('/api/auth/refresh', async () => {
        refreshes += 1;
        await new Promise((resolve) => setTimeout(resolve, 10));
        return HttpResponse.json({ accessToken: 't', tokenType: 'Bearer', expiresIn: 900 });
      }),
    );

    await Promise.all([refreshSession(), refreshSession()]);

    expect(refreshes).toBe(1);
  });
});
