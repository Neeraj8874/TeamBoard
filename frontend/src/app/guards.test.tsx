import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { afterEach, describe, expect, it } from 'vitest';
import { forgetSession } from '@/shared/api/http';
import { useAuth } from '@/shared/auth/AuthContext';
import { csrf, me, refreshFails, refreshOk } from '@/test/handlers';
import { renderRoutes } from '@/test/render';
import { server } from '@/test/server';
import { RequireAuth } from './guards';

function Private() {
  const { signOut } = useAuth();
  return (
    <button type="button" onClick={() => void signOut()}>
      Sign out
    </button>
  );
}

function Login() {
  const from = (window.history.state as { usr?: { from?: { pathname: string } } } | null)?.usr
    ?.from;
  return <p>login page{from ? `, back to ${from.pathname}` : ''}</p>;
}

const routes = [
  { path: '/login', element: <Login /> },
  { element: <RequireAuth />, children: [{ path: '/private', element: <Private /> }] },
];

describe('RequireAuth', () => {
  afterEach(() => forgetSession());

  it('shouldRememberThePage_whenTheVisitorIsNotSignedIn', async () => {
    server.use(csrf, refreshFails);

    const { router } = renderRoutes(routes, '/private');

    await screen.findByText(/login page/);
    expect((router.state.location.state as { from: { pathname: string } }).from.pathname).toBe(
      '/private',
    );
  });

  it('shouldForgetThePage_afterADeliberateSignOut', async () => {
    server.use(
      csrf,
      refreshOk(),
      me(),
      http.delete('/api/sessions/current', () => new HttpResponse(null, { status: 204 })),
    );
    const { router } = renderRoutes(routes, '/private');

    await userEvent.click(await screen.findByRole('button', { name: 'Sign out' }));

    await screen.findByText(/login page/);
    expect(router.state.location.state).toBeNull();
  });
});
