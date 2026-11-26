import { screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { csrf, me, refreshFails, refreshOk } from '@/test/handlers';
import { renderWithProviders } from '@/test/render';
import { server } from '@/test/server';
import { forgetSession } from '../api/http';
import { useAuth } from './AuthContext';
import { tokenStore } from './tokenStore';

function Status() {
  const { status, user } = useAuth();
  return <p>{status === 'authenticated' ? `signed in as ${user?.email ?? ''}` : status}</p>;
}

describe('AuthProvider', () => {
  afterEach(() => forgetSession());

  it('shouldRestoreTheSessionSilently_fromTheRefreshCookie', async () => {
    server.use(csrf, refreshOk('restored'), me());

    renderWithProviders(<Status />);

    expect(await screen.findByText('signed in as ada@example.com')).toBeInTheDocument();
    expect(tokenStore.accessToken()).toBe('restored');
  });

  it('shouldBeAnonymous_whenThereIsNoSessionToRestore', async () => {
    server.use(csrf, refreshFails);

    renderWithProviders(<Status />);

    expect(await screen.findByText('anonymous')).toBeInTheDocument();
    expect(tokenStore.accessToken()).toBeNull();
  });
});
