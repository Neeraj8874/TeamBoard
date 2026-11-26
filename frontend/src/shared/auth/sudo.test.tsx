import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { useState } from 'react';
import { afterEach, describe, expect, it } from 'vitest';
import { csrf, me, problem, refreshOk } from '@/test/handlers';
import { renderWithProviders } from '@/test/render';
import { server } from '@/test/server';
import { api, forgetSession } from '../api/http';
import { useSudo } from './sudo';

function SensitiveAction() {
  const withSudo = useSudo();
  const [result, setResult] = useState('idle');
  return (
    <>
      <button
        type="button"
        onClick={() =>
          void withSudo(() => api('DELETE', '/api/sensitive')).then(
            () => setResult('done'),
            () => setResult('refused'),
          )
        }
      >
        Do it
      </button>
      <p>{result}</p>
    </>
  );
}

describe('useSudo', () => {
  afterEach(() => forgetSession());

  it('shouldAskForThePassword_thenRetryTheAction', async () => {
    let recent = false;
    let reauthBody: unknown = null;
    server.use(
      csrf,
      refreshOk(),
      me(),
      http.delete('/api/sensitive', () =>
        recent
          ? new HttpResponse(null, { status: 204 })
          : problem(403, 'reauthentication-required'),
      ),
      http.post('/api/sessions/current/reauthenticate', async ({ request }) => {
        reauthBody = await request.json();
        recent = true;
        return new HttpResponse(null, { status: 204 });
      }),
    );
    renderWithProviders(<SensitiveAction />);

    await userEvent.click(await screen.findByRole('button', { name: 'Do it' }));
    await userEvent.type(await screen.findByLabelText('Password'), 'my password');
    await userEvent.click(screen.getByRole('button', { name: 'Confirm' }));

    expect(await screen.findByText('done')).toBeInTheDocument();
    expect(reauthBody).toEqual({ password: 'my password' });
  });

  it('shouldGiveUp_whenThePromptIsCancelled', async () => {
    server.use(
      csrf,
      refreshOk(),
      me(),
      http.delete('/api/sensitive', () => problem(403, 'reauthentication-required')),
    );
    renderWithProviders(<SensitiveAction />);

    await userEvent.click(await screen.findByRole('button', { name: 'Do it' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Cancel' }));

    expect(await screen.findByText('refused')).toBeInTheDocument();
  });
});
