import { expect, test } from '@playwright/test';
import { signIn, signOut, signUpAndVerify, uniqueEmail } from './support/app';
import { currentStep, totp, waitForStepAfter } from './support/totp';

test('a user enrols in TOTP two-factor sign-in and then signs in with a code', async ({ page }) => {
  const email = uniqueEmail('mfa');
  await signUpAndVerify(page, email, 'Tess Totp');
  await signIn(page, email);
  await expect(page.getByRole('heading', { name: 'Your organizations', level: 1 })).toBeVisible();

  await page.getByRole('link', { name: 'Tess Totp' }).click();
  await page.getByRole('button', { name: 'Set up two-factor sign-in' }).click();
  await expect(page.getByRole('img', { name: 'Authenticator setup QR code' })).toBeVisible();
  const secret = (await page.locator('code').first().innerText()).trim();
  const enrolledStep = currentStep();
  await page.getByLabel('Code from the app').fill(totp(secret, enrolledStep));
  await page.getByRole('button', { name: 'Turn on' }).click();
  await expect(page.getByText('Store these backup codes somewhere safe.')).toBeVisible();
  const backupCodes = await page.locator('ul.font-mono li').allInnerTexts();
  expect(backupCodes).toHaveLength(10);
  await page.getByRole('button', { name: 'I have saved them' }).click();
  await expect(page.getByText('Two-factor sign-in is on.')).toBeVisible();

  await signOut(page);
  await signIn(page, email);
  await expect(page.getByRole('heading', { name: 'Two-factor verification' })).toBeVisible();
  expect(page.url()).not.toContain('mfa'.concat('Token'));
  await page.getByLabel('Code').fill('000000');
  await page.getByRole('button', { name: 'Verify' }).click();
  await expect(page.getByRole('alert')).toBeVisible();

  // The enrolment code's time step is spent: wait for the next one.
  await waitForStepAfter(enrolledStep);
  await page.getByLabel('Code').fill(totp(secret));
  await page.getByRole('button', { name: 'Verify' }).click();
  await expect(page.getByRole('heading', { name: 'Your organizations', level: 1 })).toBeVisible();
});
