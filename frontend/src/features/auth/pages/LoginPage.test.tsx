import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { afterEach, describe, expect, it } from 'vitest';
import { forgetSession } from '@/shared/api/http';
import { tokenStore } from '@/shared/auth/tokenStore';
import { csrf, me, problem, refreshFails } from '@/test/handlers';
import { renderRoutes } from '@/test/render';
import { server } from '@/test/server';
import { MfaChallengePage } from './MfaChallengePage';
import { LoginPage } from './LoginPage';

const routes = [
  { path: '/login', element: <LoginPage /> },
  { path: '/mfa', element: <MfaChallengePage /> },
  { path: '/', element: <p>Home page</p> },
];

function anonymousVisitor() {
  server.use(
    csrf,
    refreshFails,
    http.get('/api/auth/oauth/providers', () => HttpResponse.json({ providers: [] })),
  );
}

describe('LoginPage', () => {
  afterEach(() => forgetSession());

  it('shouldValidateAccessibly_beforeCallingTheServer', async () => {
    anonymousVisitor();
    renderRoutes(routes, '/login');

    await userEvent.click(await screen.findByRole('button', { name: 'Sign in' }));

    const email = screen.getByLabelText('Email');
    expect(email).toHaveAttribute('aria-invalid', 'true');
    expect(email).toHaveAccessibleDescription('Enter a valid email address.');
    expect(screen.getByLabelText('Password')).toHaveAccessibleDescription('Enter your password.');
  });

  it('shouldSignIn_andGoHome', async () => {
    anonymousVisitor();
    server.use(
      http.post('/api/auth/login', () =>
        HttpResponse.json({ accessToken: 'access', tokenType: 'Bearer', expiresIn: 900 }),
      ),
      me(),
    );
    renderRoutes(routes, '/login');

    await userEvent.type(await screen.findByLabelText('Email'), 'ada@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'correct horse battery');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByText('Home page')).toBeInTheDocument();
    expect(tokenStore.accessToken()).toBe('access');
  });

  it('shouldContinueWithTheSecondFactor_keepingTheChallengeOutOfTheUrl', async () => {
    anonymousVisitor();
    let verified: unknown = null;
    server.use(
      http.post('/api/auth/login', () =>
        HttpResponse.json({ mfaToken: 'pending-secret', tokenType: 'mfa_pending', expiresIn: 300 }),
      ),
      http.post('/api/auth/mfa/verify', async ({ request }) => {
        verified = await request.json();
        return HttpResponse.json({ accessToken: 'access', tokenType: 'Bearer', expiresIn: 900 });
      }),
      me(),
    );
    const { router } = renderRoutes(routes, '/login');

    await userEvent.type(await screen.findByLabelText('Email'), 'ada@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'correct horse battery');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));
    await userEvent.type(await screen.findByLabelText('Code'), '123456');
    expect(router.state.location.pathname).toBe('/mfa');
    expect(router.state.location.search).not.toContain('pending-secret');
    await userEvent.click(screen.getByRole('button', { name: 'Verify' }));

    expect(await screen.findByText('Home page')).toBeInTheDocument();
    expect(verified).toEqual({ mfaToken: 'pending-secret', code: '123456' });
  });

  it('shouldAnnounceAFailedSignIn', async () => {
    anonymousVisitor();
    server.use(
      http.post('/api/auth/login', () =>
        problem(401, 'invalid-credentials', 'Invalid email or password.'),
      ),
    );
    renderRoutes(routes, '/login');

    await userEvent.type(await screen.findByLabelText('Email'), 'ada@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'wrong password');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password.');
  });

  it('shouldShowProviderButtons_onlyWhenOAuthIsConfigured', async () => {
    server.use(
      csrf,
      refreshFails,
      http.get('/api/auth/oauth/providers', () => HttpResponse.json({ providers: ['github'] })),
    );
    renderRoutes(routes, '/login');

    expect(await screen.findByRole('link', { name: 'Continue with GitHub' })).toHaveAttribute(
      'href',
      '/oauth2/authorization/github',
    );
  });
});
