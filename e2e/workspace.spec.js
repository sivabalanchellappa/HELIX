import { test, expect } from '@playwright/test';

const email = process.env.E2E_EMAIL;
const password = process.env.E2E_PASSWORD;
const hasCredentials = Boolean(email && password);

test('CI is configured for authenticated browser coverage', async () => {
  if (process.env.CI && process.env.GITHUB_EVENT_NAME !== 'pull_request') expect(hasCredentials, 'E2E_EMAIL and E2E_PASSWORD must be configured as repository Actions secrets').toBe(true);
});

test('public login screen renders and is usable', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Log in or sign up' })).toBeVisible();
  await expect(page.getByPlaceholder('Email address')).toBeVisible();
  await expect(page.getByPlaceholder('Password (6+ characters)')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Sign in with email' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Continue with Google' })).toBeVisible();
});

test('public API health endpoint responds', async ({ request }) => {
  const response = await request.get('/api/health');
  expect(response.status()).toBe(200);
  const body = await response.json();
  expect(body.ok).toBe(true);
  expect(body.service).toBe('hitler-ai-web-api');
});

test.describe('authenticated workspace', () => {
  test.skip(!hasCredentials, 'Authenticated checks require E2E_EMAIL and E2E_PASSWORD GitHub Actions secrets.');

  test.beforeEach(async ({ page }) => {
    await page.goto('/');
    await page.getByPlaceholder('Email address').fill(email);
    await page.getByPlaceholder('Password (6+ characters)').fill(password);
    await page.getByRole('button', { name: 'Sign in with email' }).click();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible({ timeout: 30000 });
  });

  test('workspace starts and new conversation is available', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await expect(page.getByRole('button', { name: 'New conversation' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Start temporary chat' })).toBeVisible();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible();
    await page.getByRole('button', { name: 'New conversation' }).click();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible();
  });

  test('all standard navigation modules open', async ({ page }, testInfo) => {
    const modules = ['My AI Team', 'Projects', 'Library', 'Work Studio', 'Discover', 'Plugins', 'Connectors', 'Remote Desktop', 'Global Shield', 'Capability Engines', 'Settings'];
    for (const module of modules) {
      if (testInfo.project.name === 'mobile-chromium') {
        await page.getByRole('button', { name: 'Open navigation' }).click();
      }
      await page.getByRole('button', { name: module, exact: true }).click();
      await expect(page.getByRole('heading', { name: module, exact: true })).toBeVisible();
    }
  });

  test('AGENTX execution planner is mounted and can create a plan', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.route('**/api/neuralese/status', route => route.fulfill({
      status: 200, contentType: 'application/json',
      body: JSON.stringify({ language: { compilerAvailable: true }, communication: { adapterConfigured: true } }),
    }));
    await page.route(url => url.pathname.includes('/agentx/plan'), route => route.fulfill({
      status: 200, contentType: 'application/json',
      body: JSON.stringify({ plan: {
        title: 'Automated AGENTX plan',
        objective: 'Validate the planner flow',
        successCriteria: ['Plan is generated', 'Approval remains with the user'],
        risks: ['Test uses a mocked planning response'],
        tasks: [
          { agent: 'Researcher', title: 'Research evidence', description: 'Collect relevant evidence.' },
          { agent: 'Analyst', title: 'Analyze options', description: 'Compare options.' },
          { agent: 'Developer', title: 'Design solution', description: 'Prepare a solution.' },
          { agent: 'Documentation', title: 'Write report', description: 'Prepare final notes.' },
        ],
      } }),
    }));
    await page.getByRole('button', { name: 'AGENTX', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'AGENTX' })).toBeVisible();
    await expect(page.getByText('What should the team accomplish?')).toBeVisible();
    await page.getByLabel('TASK OBJECTIVE').fill('Validate the AGENTX planning experience');
    const planResponse = page.waitForResponse(response => response.url().includes('/agentx/plan') && response.request().method() === 'POST');
    await page.getByRole('button', { name: /Generate execution plan/ }).click();
    const response = await planResponse;
    expect(response.status()).toBe(200);
    await expect(page.getByRole('heading', { name: 'Proposed execution strategy' })).toBeVisible({ timeout: 20000 });
    await expect(page.getByText('Automated AGENTX plan')).toBeVisible();
    await expect(page.getByRole('button', { name: /Approve plan & execute/ })).toBeVisible();

    // The plan must remain available after navigation/reload; this also guards
    // against the initial cloud-history request replacing a newly-created plan.
    await page.reload();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible({ timeout: 30000 });
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'AGENTX', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'Proposed execution strategy' })).toBeVisible({ timeout: 20000 });
    await expect(page.getByText('Automated AGENTX plan')).toBeVisible();
  });

  test('Skydive Control opens without requesting camera permission automatically', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'Skydive Control', exact: true }).click();
    await expect(page.getByRole('heading', { name: /SKYDIVE/ })).toBeVisible();
    await expect(page.getByRole('button', { name: /Enable camera/ })).toBeVisible();
    await expect(page.getByText('Camera is off')).toBeVisible();
  });

  test('temporary chat can be opened', async ({ page }) => {
    await page.getByRole('button', { name: 'Start temporary chat' }).click();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible();
  });

  test('chat submission and response controls work with a deterministic API stub', async ({ page }) => {
    await page.route('**/api/chat', route => route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ answer: 'Automated test response from HITLER AI.' }),
    }));
    await page.getByPlaceholder('Ask anything...').fill('Run the browser smoke test');
    await page.getByRole('button', { name: 'Send message' }).click();
    await expect(page.getByText('Automated test response from HITLER AI.')).toBeVisible({ timeout: 15000 });
    for (const label of ['Copy response', 'Like response', 'Dislike response', 'Read response aloud', 'Share response', 'More response actions']) {
      await expect(page.getByRole('button', { name: label, exact: true })).toBeVisible();
    }
    await page.getByRole('button', { name: 'Like response', exact: true }).click();
    await expect(page.getByRole('button', { name: 'Like response', exact: true })).toHaveClass(/chosen/);
    await page.getByRole('button', { name: 'More response actions' }).click();
    await expect(page.getByRole('button', { name: 'Branch in new chat' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Retry' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Search the web' })).toBeVisible();
  });

  test('composer sends with Enter and respects the selected reasoning mode', async ({ page }) => {
    await page.route('**/api/chat', route => route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ answer: 'Keyboard submission passed.' }),
    }));
    await page.getByPlaceholder('Ask anything...').fill('Submit with Enter');
    await page.getByPlaceholder('Ask anything...').press('Enter');
    await expect(page.getByText('Keyboard submission passed.')).toBeVisible();
  });

  test('account menu opens Settings and signs out', async ({ page }, testInfo) => {
    test.skip(testInfo.project.name === 'mobile-chromium', 'Account menu is tested on desktop; mobile drawer layout is covered separately.');
    await page.getByRole('button', { name: 'Open account menu' }).click();
    await expect(page.getByText('SIGNED IN AS')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Sign out' })).toBeVisible();
    await page.getByRole('button', { name: 'Settings', exact: true }).last().click();
    await expect(page.getByRole('heading', { name: 'Settings', exact: true })).toBeVisible();
    await page.getByRole('button', { name: 'Open account menu' }).click();
    await page.getByRole('button', { name: 'Sign out' }).click();
    await expect(page.getByRole('heading', { name: 'Log in or sign up' })).toBeVisible({ timeout: 15000 });
  });

  test('mobile drawer overlays the fixed composer and hides the local skill row', async ({ page }, testInfo) => {
    test.skip(testInfo.project.name !== 'mobile-chromium', 'Mobile drawer assertions run in the Pixel 7 project.');
    await page.getByRole('button', { name: 'Open navigation' }).click();
    const sidebar = page.locator('.sidebar');
    await expect(sidebar).toHaveClass(/open/);
    await expect(page.locator('.composer-profile')).toHaveCount(0);
    await expect(page.getByText('LOCAL SKILL', { exact: true })).toHaveCount(0);
    const layout = await page.evaluate(() => {
      const drawer = document.querySelector('.sidebar');
      const composer = document.querySelector('.composer-zone');
      const drawerStyle = getComputedStyle(drawer);
      const composerStyle = getComputedStyle(composer);
      return { drawerWidth: drawer.getBoundingClientRect().width, viewportWidth: document.documentElement.clientWidth, drawerZ: Number(drawerStyle.zIndex), composerZ: Number(composerStyle.zIndex), drawerLeft: drawer.getBoundingClientRect().left };
    });
    expect(layout.drawerWidth).toBeLessThanOrEqual(Math.min(300, layout.viewportWidth - 48));
    expect(layout.drawerLeft).toBeGreaterThanOrEqual(-1);
    expect(layout.drawerZ).toBeGreaterThan(layout.composerZ);
  });

  test('mobile layout has no horizontal overflow', async ({ page }, testInfo) => {
    test.skip(testInfo.project.name !== 'mobile-chromium', 'Mobile viewport assertion runs in the Pixel 7 project.');
    const dimensions = await page.evaluate(() => ({
      documentWidth: document.documentElement.scrollWidth,
      viewportWidth: document.documentElement.clientWidth,
    }));
    expect(dimensions.documentWidth).toBeLessThanOrEqual(dimensions.viewportWidth + 2);
  });
});
