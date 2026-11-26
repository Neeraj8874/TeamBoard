import { expect, type APIRequestContext, type Page } from '@playwright/test';
import { awaitEmail, linkIn } from './mailpit';

export const PASSWORD = 'violet-tram-orbit-91';
/** Seeded dev-profile accounts (docs/LOCAL_DEVELOPMENT.md); the password is public, dev only. */
export const DEMO_PASSWORD = process.env.E2E_DEMO_PASSWORD ?? 'TeamBoard-demo-2026';
export const DEMO_MFA_SECRET =
  process.env.E2E_DEMO_MFA_SECRET ?? 'JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP';

export function uniqueEmail(label: string): string {
  return `e2e-${label}-${Date.now()}-${Math.floor(Math.random() * 1e6)}@example.com`;
}

/** Signs up through the UI and follows the verification link from Mailpit. */
export async function signUpAndVerify(page: Page, email: string, name: string): Promise<void> {
  await page.goto('/signup');
  await page.getByLabel('Name').fill(name);
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByRole('button', { name: 'Sign up' }).click();
  await expect(page.getByText('Check your email')).toBeVisible();
  await page.goto(linkIn(await awaitEmail(email, 'Verify'), '/verify-email'));
  await expect(page.getByText('Your email address is verified.')).toBeVisible();
  expect(page.url()).not.toContain('#token');
}

export async function signIn(page: Page, email: string, password = PASSWORD): Promise<void> {
  await page.goto('/login');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Sign in' }).click();
}

export async function signOut(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Sign out', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Sign in to TeamBoard' })).toBeVisible();
}

/** An access token straight from the API, to prove the server enforces what the UI hides. */
export async function apiToken(
  request: APIRequestContext,
  email: string,
  password = PASSWORD,
): Promise<string> {
  const response = await request.post('/api/auth/login', { data: { email, password } });
  expect(response.ok()).toBeTruthy();
  return ((await response.json()) as { accessToken: string }).accessToken;
}
