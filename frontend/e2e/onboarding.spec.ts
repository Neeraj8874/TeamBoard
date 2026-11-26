import { expect, test } from '@playwright/test';
import { apiToken, signIn, signOut, signUpAndVerify, uniqueEmail } from './support/app';
import { awaitEmail, linkIn } from './support/mailpit';

/**
 * The spec's main journey: signup → verify (email read from Mailpit) → login → create org →
 * invite a member → the member accepts → the member's limits hold in the UI and in the API.
 */
test('owner onboards a member whose limits are enforced in the UI and the API', async ({
  page,
  request,
}) => {
  const owner = uniqueEmail('owner');
  const member = uniqueEmail('member');

  await test.step('owner signs up, verifies and signs in', async () => {
    await signUpAndVerify(page, owner, 'Owen Owner');
    await signIn(page, owner);
    await expect(page.getByRole('heading', { name: 'Your organizations', level: 1 })).toBeVisible();
    // Tokens live in memory only.
    expect(
      await page.evaluate(() => [localStorage.length, sessionStorage.length, document.cookie]),
    ).toEqual([0, 0, '']);
  });

  const orgId = await test.step('owner creates an org, a project and a task', async () => {
    await page.getByLabel('Name').fill('E2E Org');
    await page.getByRole('button', { name: 'Create' }).click();
    await expect(page.getByRole('heading', { name: 'Projects', level: 1 })).toBeVisible();
    const id = /\/orgs\/([0-9a-f-]+)/.exec(page.url())![1]!;
    await page.getByLabel('Name').fill('Launch');
    await page.getByLabel('Description').fill('Go live');
    await page.getByRole('button', { name: 'Create project' }).click();
    await page.getByRole('link', { name: 'Launch' }).click();
    await page.getByLabel('Title').fill('Owner task');
    await page.getByRole('button', { name: 'Add task' }).click();
    await expect(page.getByRole('link', { name: 'Owner task' })).toBeVisible();
    return id;
  });

  await test.step('owner invites the member', async () => {
    await page.getByRole('link', { name: 'Members' }).click();
    await page.getByLabel('Email').fill(member);
    await page.getByLabel('Role').selectOption('MEMBER');
    await page.getByRole('button', { name: 'Send invitation' }).click();
    await expect(page.getByText('Invitation sent.')).toBeVisible();
    await signOut(page);
  });

  await test.step('the member signs up, then accepts from the emailed link', async () => {
    const invitation = linkIn(await awaitEmail(member, 'invit'), '/invitations/accept');
    await signUpAndVerify(page, member, 'Mia Member');
    await page.goto(invitation);
    // Not signed in yet: sign-in first, then straight back to the invitation (fragment kept).
    await page.getByLabel('Email').fill(member);
    await page.getByLabel('Password').fill('violet-tram-orbit-91');
    await page.getByRole('button', { name: 'Sign in' }).click();
    await expect(page.getByText('You joined as member.')).toBeVisible();
    await page.getByRole('link', { name: 'Open the organization' }).click();
  });

  await test.step("the UI offers only the member's permissions", async () => {
    await expect(page.getByRole('heading', { name: 'Projects', level: 1 })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'New project' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Delete' })).toHaveCount(0);
    await page.getByRole('link', { name: 'Launch' }).click();
    await expect(page.getByRole('button', { name: 'Add task' })).toBeVisible();
    await page.getByRole('link', { name: 'Owner task' }).click();
    await expect(page.getByRole('button', { name: 'Delete task' })).toHaveCount(0);
    await expect(page.getByLabel('Title')).toHaveCount(0);
    await page.getByRole('link', { name: 'Members' }).click();
    await expect(page.getByRole('button', { name: 'Send invitation' })).toHaveCount(0);
  });

  await test.step('the server refuses what the UI hides', async () => {
    const token = await apiToken(request, member);
    const headers = { Authorization: `Bearer ${token}` };
    const createProject = await request.post(`/api/orgs/${orgId}/projects`, {
      headers,
      data: { name: 'Sneaky', description: '' },
    });
    expect(createProject.status()).toBe(403);
    const invite = await request.post(`/api/orgs/${orgId}/invitations`, {
      headers,
      data: { email: uniqueEmail('x'), role: 'MEMBER' },
    });
    expect(invite.status()).toBe(403);
    const audit = await request.get(`/api/orgs/${orgId}/audit-log`, { headers });
    expect(audit.status()).toBe(403);
  });
});
