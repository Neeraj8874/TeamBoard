import { expect, test } from '@playwright/test';
import { DEMO_MFA_SECRET, DEMO_PASSWORD, signIn } from './support/app';
import { currentStep, totp, waitForStepAfter } from './support/totp';

/** Security behaviour on the seeded demo data (dev profile). */
test.describe('on the demo data', () => {
  test('a session survives a reload through the HttpOnly refresh cookie only', async ({ page }) => {
    await signIn(page, 'member@acme.example.com', DEMO_PASSWORD);
    await expect(page.getByRole('link', { name: 'Acme Corp' })).toBeVisible();
    await page.reload();
    await expect(page.getByRole('link', { name: 'Acme Corp' })).toBeVisible();
    const cookies = await page.context().cookies();
    expect(cookies.find((cookie) => cookie.name === 'tb_refresh')).toMatchObject({
      httpOnly: true,
      sameSite: 'Strict',
      path: '/api/auth/refresh',
    });
  });

  test("another tenant's org is invisible (404), even by direct URL", async ({ page, request }) => {
    const globex = await request.post('/api/auth/login', {
      data: { email: 'owner@globex.example.com', password: DEMO_PASSWORD },
    });
    const token = ((await globex.json()) as { accessToken: string }).accessToken;
    const orgs = (await (
      await request.get('/api/orgs', { headers: { Authorization: `Bearer ${token}` } })
    ).json()) as {
      content: { id: string }[];
    };
    await signIn(page, 'member@acme.example.com', DEMO_PASSWORD);
    await expect(page.getByRole('link', { name: 'Acme Corp' })).toBeVisible();

    await page.goto(`/orgs/${orgs.content[0]!.id}/members`);

    await expect(page.getByRole('alert')).toContainText(/not found|does not exist/i);
  });

  test('the seeded MFA account needs its documented TOTP secret', async ({ page }) => {
    await signIn(page, 'mfa@acme.example.com', DEMO_PASSWORD);
    // A previous run may have spent this time step (replay protection): use a fresh one.
    const step = currentStep();
    await page.getByLabel('Code').fill(totp(DEMO_MFA_SECRET, step));
    await page.getByRole('button', { name: 'Verify' }).click();
    const signedIn = page.getByRole('link', { name: 'Acme Corp' });
    const refused = await page
      .getByRole('alert')
      .waitFor({ timeout: 2_000 })
      .then(
        () => true,
        () => false,
      );
    if (refused) {
      await waitForStepAfter(step);
      await page.getByLabel('Code').fill(totp(DEMO_MFA_SECRET));
      await page.getByRole('button', { name: 'Verify' }).click();
    }
    await expect(signedIn).toBeVisible();
  });

  test('a super-admin impersonates with a banner and no access to security settings', async ({
    page,
  }) => {
    await signIn(page, 'superadmin@teamboard.example.com', DEMO_PASSWORD);
    await page.getByRole('link', { name: 'Admin', exact: true }).click();
    await page.getByLabel('Email contains').fill('viewer@acme');
    await page.getByRole('button', { name: 'Search' }).click();
    await page.getByRole('button', { name: 'Impersonate' }).click();
    await page.getByLabel('Reason (e.g. a support ticket)').fill('E2E: checking the viewer board');
    await page.getByRole('button', { name: 'Start impersonating' }).click();

    const banner = page
      .getByRole('alert')
      .filter({ hasText: 'You are impersonating viewer@acme.example.com' });
    await expect(banner).toBeVisible();
    await page.getByRole('link', { name: 'Victor Viewer' }).click();
    await expect(
      page.getByText('Security settings are not available while impersonating a user.'),
    ).toBeVisible();

    await banner.getByRole('button', { name: 'Exit impersonation' }).click();
    await expect(banner).toHaveCount(0);
    await expect(page.getByRole('heading', { name: 'Users', level: 1 })).toBeVisible();
  });
});
