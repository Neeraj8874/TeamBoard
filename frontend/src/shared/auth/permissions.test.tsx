import { QueryClientProvider } from '@tanstack/react-query';
import { render, screen } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { server } from '@/test/server';
import { testQueryClient } from '@/test/render';
import { Can, OrgProvider, usePermission } from './permissions';

const ORG = '11111111-1111-1111-1111-111111111111';

function permissionsAre(permissions: string[]) {
  server.use(
    http.get(`/api/orgs/${ORG}/me/permissions`, () =>
      HttpResponse.json({ orgId: ORG, role: 'MEMBER', permissions }),
    ),
  );
}

function Probe({ code }: { code: string }) {
  return <p>{usePermission(code) ? `may ${code}` : `may not ${code}`}</p>;
}

function renderInOrg(children: React.ReactNode) {
  return render(
    <QueryClientProvider client={testQueryClient()}>
      <OrgProvider orgId={ORG}>{children}</OrgProvider>
    </QueryClientProvider>,
  );
}

describe('<Can> and usePermission', () => {
  it('shouldRenderChildren_whenTheServerGrantsThePermission', async () => {
    permissionsAre(['task:read', 'task:delete']);

    renderInOrg(
      <Can permission="task:delete">
        <button type="button">Delete task</button>
      </Can>,
    );

    expect(await screen.findByRole('button', { name: 'Delete task' })).toBeInTheDocument();
  });

  it('shouldRenderTheFallback_whenThePermissionIsMissing', async () => {
    permissionsAre(['task:read']);

    renderInOrg(
      <Can permission="task:delete" fallback={<p>Read only</p>}>
        <button type="button">Delete task</button>
      </Can>,
    );

    expect(await screen.findByText('Read only')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Delete task' })).not.toBeInTheDocument();
  });

  it('shouldAcceptAnyOfSeveralPermissions', async () => {
    permissionsAre(['task:update-own']);

    renderInOrg(
      <Can permission={['task:update', 'task:update-own']}>
        <p>Editable</p>
      </Can>,
    );

    expect(await screen.findByText('Editable')).toBeInTheDocument();
  });

  it('shouldDenyWhileLoading_andThenReflectTheServer', async () => {
    permissionsAre(['project:create']);

    renderInOrg(<Probe code="project:create" />);

    expect(screen.getByText('may not project:create')).toBeInTheDocument();
    expect(await screen.findByText('may project:create')).toBeInTheDocument();
  });
});
