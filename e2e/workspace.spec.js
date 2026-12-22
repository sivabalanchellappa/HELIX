import { test, expect } from '@playwright/test';

const email = process.env.E2E_EMAIL;
const password = process.env.E2E_PASSWORD;
const hasCredentials = Boolean(email && password);

test('public login screen renders and is usable', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Log in or sign up' })).toBeVisible();
  await expect(page.getByPlaceholder('Email address')).toBeVisible();
  await expect(page.getByPlaceholder('Password (6+ characters)')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Sign in with email' })).toBeVisible();
});

test.describe('authenticated workspace', () => {
  test.skip(!hasCredentials, 'Set E2E_EMAIL and E2E_PASSWORD in GitHub Actions Secrets to enable authenticated tests.');

  test.beforeEach(async ({ page }) => {
    await page.goto('/');
    await page.getByPlaceholder('Email address').fill(email);
    await page.getByPlaceholder('Password (6+ characters)').fill(password);
    await page.getByRole('button', { name: 'Sign in with email' }).click();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible({ timeout: 30000 });
  });

  test('home workspace and navigation load', async ({ page }) => {
    await expect(page.getByRole('button', { name: 'New conversation' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Start temporary chat' })).toBeVisible();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible();
    await page.getByRole('button', { name: 'New conversation' }).click();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible();
  });

  test('account menu signs out and returns to login', async ({ page }) => {
    await page.getByRole('button', { name: 'Open account menu' }).click();
    await expect(page.getByText('SIGNED IN AS')).toBeVisible();
    await page.getByRole('button', { name: 'Sign out' }).click();
    await expect(page.getByRole('heading', { name: 'Log in or sign up' })).toBeVisible({ timeout: 15000 });
  });

  test('temporary chat can be opened', async ({ page }) => {
    await page.getByRole('button', { name: 'Start temporary chat' }).click();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible();
  });

  test('chat send and assistant response actions work', async ({ page }) => {
    await page.route('**/api/chat', route => route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ answer: 'Automated test response from HITLER AI.' }),
    }));
    await page.getByPlaceholder('Ask anything...').fill('Run the browser smoke test');
    await page.getByRole('button', { name: 'Send message' }).click();
    await expect(page.getByText('Automated test response from HITLER AI.')).toBeVisible({ timeout: 15000 });
    for (const label of ['Copy response', 'Like response', 'Dislike response', 'Read response aloud', 'Share response', 'More response actions']) {
      await expect(page.getByRole('button', { name: label })).toBeVisible();
    }
    await page.getByRole('button', { name: 'More response actions' }).click();
    await expect(page.getByRole('button', { name: 'Branch in new chat' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Retry' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Search the web' })).toBeVisible();
  });

  test('mobile workspace stays within viewport', async ({ page }) => {
    const viewport = page.viewportSize();
    if (!viewport) test.skip();
    const dimensions = await page.evaluate(() => ({
      documentWidth: document.documentElement.scrollWidth,
      viewportWidth: document.documentElement.clientWidth,
    }));
    expect(dimensions.documentWidth).toBeLessThanOrEqual(dimensions.viewportWidth + 2);
  });
});
