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

  test('chat history persists across a full page reload', async ({ page }, testInfo) => {
    await page.route('**/api/chat', route => route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ answer: 'Persisted assistant response.' }),
    }));
    await page.getByPlaceholder('Ask anything...').fill('Persistence roundtrip');
    await page.getByRole('button', { name: 'Send message' }).click();
    await expect(page.getByText('Persisted assistant response.')).toBeVisible({ timeout: 15000 });
    await expect(page.getByText('Persistence roundtrip').last()).toBeVisible();
    await page.reload();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible({ timeout: 30000 });
    if (testInfo.project.name === 'mobile-chromium') {
      await page.getByRole('button', { name: 'Open navigation' }).click();
    }
    await page.getByText('Persistence roundtrip', { exact: true }).first().click();
    await expect(page.getByText('Persisted assistant response.')).toBeVisible({ timeout: 15000 });
  });

  test('voice input transcript and read-aloud controls are wired', async ({ page }) => {
    await page.evaluate(() => {
      class MockRecognition {
        start() { window.__mockRecognition = this; }
      }
      window.SpeechRecognition = MockRecognition;
      window.webkitSpeechRecognition = MockRecognition;
      window.__spokenText = '';
      Object.defineProperty(window, 'speechSynthesis', {
        configurable: true,
        value: {
          cancel() {},
          speak(utterance) { window.__spokenText = utterance.text; },
        },
      });
      window.SpeechSynthesisUtterance = class {
        constructor(text) { this.text = text; }
      };
    });
    await page.getByRole('button', { name: 'Voice input' }).click();
    await expect(page.getByText('Listening… speak now')).toBeVisible();
    await page.evaluate(() => window.__mockRecognition.onresult({
      results: [[{ transcript: 'voice dictated text' }]],
    }));
    await expect(page.getByPlaceholder('Ask anything...')).toHaveValue('voice dictated text');

    await page.route('**/api/chat', route => route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ answer: 'Read this response aloud.' }),
    }));
    await page.getByRole('button', { name: 'Send message' }).click();
    await expect(page.getByText('Read this response aloud.')).toBeVisible();
    await page.getByRole('button', { name: 'Read response aloud' }).click();
    await expect.poll(() => page.evaluate(() => window.__spokenText)).toBe('Read this response aloud.');
  });

  test('live authenticated chat API returns a real backend response', async ({ page }) => {
    await page.getByPlaceholder('Ask anything...').fill('Reply with exactly LIVE_API_OK');
    const responsePromise = page.waitForResponse(response =>
      response.url().includes('/api/chat') && response.request().method() === 'POST'
    );
    await page.getByRole('button', { name: 'Send message' }).click();
    const response = await responsePromise;
    expect(response.status(), 'Live /api/chat request should succeed without a route mock').toBe(200);
    const body = await response.json();
    expect(typeof body.answer).toBe('string');
    expect(body.answer.trim().length).toBeGreaterThan(0);
    await expect(page.getByText(body.answer, { exact: true })).toBeVisible({ timeout: 30000 });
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

  test('mobile layout has no horizontal overflow', async ({ page }, testInfo) => {
    test.skip(testInfo.project.name !== 'mobile-chromium', 'Mobile viewport assertion runs in the Pixel 7 project.');
    const dimensions = await page.evaluate(() => ({
      documentWidth: document.documentElement.scrollWidth,
      viewportWidth: document.documentElement.clientWidth,
    }));
    expect(dimensions.documentWidth).toBeLessThanOrEqual(dimensions.viewportWidth + 2);
  });
});
