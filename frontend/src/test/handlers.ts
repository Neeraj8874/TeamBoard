import { http, HttpResponse } from 'msw';

export const USER = {
  id: '00000000-0000-0000-0000-000000000001',
  email: 'ada@example.com',
  name: 'Ada',
  emailVerified: true,
  hasPassword: true,
  mfaEnabled: false,
  superAdmin: false,
};

export const csrf = http.get('/api/auth/csrf', () =>
  HttpResponse.json({ headerName: 'X-XSRF-TOKEN', token: 'csrf-token' }),
);

export const refreshOk = (token = 'refreshed-token') =>
  http.post('/api/auth/refresh', () =>
    HttpResponse.json({ accessToken: token, tokenType: 'Bearer', expiresIn: 900 }),
  );

export const refreshFails = http.post('/api/auth/refresh', () =>
  HttpResponse.json(
    { type: 'urn:teamboard:problem:invalid-refresh-token', status: 401, detail: 'No session' },
    { status: 401 },
  ),
);

export const me = (user = USER) => http.get('/api/users/me', () => HttpResponse.json(user));

export const problem = (status: number, code: string, detail = 'Problem') =>
  HttpResponse.json({ type: `urn:teamboard:problem:${code}`, status, detail }, { status });
