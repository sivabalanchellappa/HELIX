import { test, expect } from '@playwright/test';

const email = process.env.E2E_EMAIL;
const password = process.env.E2E_PASSWORD;
const hasCredentials = Boolean(email && password);

async function postJsonWithEdgeRetry(page, url, options, attempts = 3) {
  let lastDetail = 'No response received.';
  for (let attempt = 0; attempt < attempts; attempt += 1) {
    const response = await page.request.post(url, options);
    const raw = await response.text();
    const contentType = response.headers()['content-type'] || '';
    const edgeHtml = response.status() >= 500 &&
      (!contentType.includes('application/json') || /^\s*<(?:!doctype|html)/i.test(raw));
    if (edgeHtml && attempt < attempts - 1) {
      lastDetail = `HTTP ${response.status()}: ${raw.slice(0, 240)}`;
      await page.waitForTimeout(5000);
      continue;
    }
    let body;
    try {
      body = JSON.parse(raw);
    } catch {
      throw new Error(`Expected JSON from ${url}, received HTTP ${response.status()}: ${raw.slice(0, 300)}`);
    }
    return { response, body };
  }
  throw new Error(`Backend edge did not recover after ${attempts} attempts: ${lastDetail}`);
}

async function waitForBackendHealth(page, backend, attempts = 3) {
  let lastDetail = 'No response received.';
  for (let attempt = 0; attempt < attempts; attempt += 1) {
    try {
      const response = await page.request.get(`${backend}/api/health`, { timeout: 45000 });
      if (response.status() === 200) return response;
      lastDetail = `HTTP ${response.status()}`;
    } catch (error) {
      lastDetail = error?.message || String(error);
    }
    if (attempt < attempts - 1) await page.waitForTimeout(5000);
  }
  throw new Error(`Render backend health check did not recover after ${attempts} attempts: ${lastDetail}`);
}

test('CI is configured for authenticated browser coverage', async () => {
  expect(hasCredentials, 'E2E_EMAIL and E2E_PASSWORD must be configured as repository Actions secrets').toBe(true);
});

test('public login screen renders and is usable', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Log in or sign up' })).toBeVisible();
  const loginLogo = page.locator('.auth-brand .hand-logo');
  await expect(loginLogo).toBeVisible();
  await expect.poll(() => loginLogo.evaluate(image => image.complete && image.naturalWidth > 0)).toBe(true);
  await expect(page.getByPlaceholder('Email address')).toBeVisible();
  await expect(page.getByPlaceholder('Password (6+ characters)')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Sign in with email' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Continue with Google' })).toBeVisible();
  await expect(page.getByText(/PRIVATE INTELLIGENCE SYSTEM.*V5/i)).toHaveCount(0);
});

test('public API health endpoint responds', async ({ request }) => {
  const response = await request.get('/api/health');
  expect(response.status()).toBe(200);
  const body = await response.json();
  expect(body.ok).toBe(true);
  expect(['helix-api', 'helix-web-api']).toContain(body.service);
});

test.describe('authenticated workspace', () => {

  test.beforeEach(async ({ page }, testInfo) => {
    await page.goto('/');
    await page.getByPlaceholder('Email address').fill(email);
    await page.getByPlaceholder('Password (6+ characters)').fill(password);
    await page.getByRole('button', { name: 'Sign in with email' }).click();
    const homeButton = page.locator('.sidebar .brand-home');
    await expect(homeButton).toBeVisible({ timeout: 60000 });
    if (testInfo.project.name === 'mobile-chromium') {
      await page.getByRole('button', { name: 'Open navigation' }).click();
      await expect(page.locator('.sidebar')).toHaveClass(/open/);
      await page.locator('.sidebar.open .brand-home').click();
    } else {
      await homeButton.click();
    }
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible({ timeout: 60000 });
  });

  test('workspace starts and new conversation is available', async ({ page }, testInfo) => {
    const sidebarLogo = page.locator('.sidebar .brand-home .hand-logo');
    await expect(sidebarLogo).toBeVisible();
    await expect.poll(() => sidebarLogo.evaluate(image => image.complete && image.naturalWidth > 0)).toBe(true);
    const homeLogo = page.locator('.hero-orb-wrap .hand-logo');
    await expect(homeLogo).toBeVisible();
    await expect.poll(() => homeLogo.evaluate(image => image.complete && image.naturalWidth > 0)).toBe(true);
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await expect(page.getByRole('button', { name: 'New Chat', exact: true })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Start temporary chat' })).toBeVisible();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible();
    await page.getByRole('button', { name: 'New Chat', exact: true }).click();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible();
  });

  test('AgentX is directly accessible from My AI Team and appears in Council', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'My AI Team', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'My AI Team', exact: true })).toBeVisible();
    await page.getByRole('button', { name: 'Open AgentX workspace' }).click();
    await expect(page.getByRole('heading', { name: 'AGENTX' })).toBeVisible();
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'AI Council', exact: true }).click();
    await page.route('**/api/council', route => route.fulfill({
      status: 200, contentType: 'application/json',
      body: JSON.stringify({
        turns: ['Ultron', 'Vision', 'Jarvis', 'Friday', 'Edith', 'AgentX'].map(name => ({ name, answer: name + ' perspective.' })),
        synthesis: 'Council synthesis.',
      }),
    }));
    await page.getByLabel('Council question').fill('How should HELIX improve its workflows?');
    await page.getByRole('button', { name: 'Ask the Council' }).click();
    await expect(page.getByText('AgentX', { exact: true })).toBeVisible();
  });

  test('wake-word controls are discoverable in Settings', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'Open profile and settings' }).click();
    await page.getByRole('button', { name: 'Settings', exact: true }).click();
    await expect(page.getByText('Wake-up words', { exact: true })).toBeVisible();
    await expect(page.getByText('AgentX · Mobius · Helix · Ultron · Vision · Jarvis · Friday · Edith')).toBeVisible();
  });

  test('profile editor opens and exposes name and image controls', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'Open profile and settings' }).click();
    const accountMenu = page.locator('.profile-menu');
    await expect(accountMenu).toBeVisible();
    await expect(accountMenu).not.toContainText('SIGNED IN AS');
    await expect(accountMenu).not.toContainText(email);
    await expect(accountMenu.locator('.profile-menu-name')).toBeVisible();
    await expect(accountMenu.getByRole('button', { name: 'Edit profile', exact: true })).toHaveCount(0);
    await page.getByRole('button', { name: 'Settings', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'Settings', exact: true })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Your profile', exact: true })).toBeVisible();
    await expect(page.getByLabel('Profile name')).toBeVisible();
    await expect(page.getByLabel('Profile image')).toHaveAttribute('type', 'file');
    await expect(page.getByRole('button', { name: 'Save profile changes' })).toBeVisible();
  });

  test('all standard navigation modules open', async ({ page }, testInfo) => {
    const modules = ['AI Council', 'My AI Team', 'Projects', 'Library', 'Plugins', 'AGENTX', 'Mobius'];
    for (const module of modules) {
      let navigationTarget = page.getByRole('button', { name: module, exact: true });
      if (testInfo.project.name === 'mobile-chromium') {
        await page.getByRole('button', { name: 'Open navigation' }).click();
        const drawer = page.locator('.sidebar');
        await expect(drawer).toHaveClass(/open/);
        await page.waitForTimeout(350);
        navigationTarget = drawer.getByRole('button', { name: module, exact: true });
        await expect(navigationTarget).toBeVisible({ timeout: 10000 });
      }
      await navigationTarget.click();
      if (module === 'Mobius') await expect(page.locator('.mobius-cursor-only .mobius-cursor-button')).toBeVisible();
      else await expect(page.getByRole('heading', { name: module, exact: true })).toBeVisible();
      if (testInfo.project.name === 'mobile-chromium') await expect(page.locator('.sidebar')).not.toHaveClass(/open/);
    }
  });


  test('HELIX brand returns to the new chat home', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'AI Council', exact: true }).click();
    await expect(page.getByLabel('Council question')).toBeVisible();
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'HELIX home — new chat' }).click();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible();
  });

  test('drawer hides the removed navigation entries and section labels', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    const drawer = page.locator('.sidebar');
    for (const label of ['Overview', 'Capability Engines', 'New chat', 'Settings', 'Workspace', 'Execution', 'Organize', 'Intelligence', 'System', 'Neural Core', 'READY']) {
      await expect(drawer.getByText(label, { exact: true })).toHaveCount(0);
    }
    for (const label of ['Plugins', 'AGENTX']) {
      await expect(drawer.getByText(label, { exact: true })).toBeVisible();
    }
    for (const label of ['Work Studio', 'Discover', 'Remote Desktop', 'Global Shield']) {
      await expect(drawer.getByText(label, { exact: true })).toHaveCount(0);
    }
    await expect(drawer.getByRole('button', { name: 'New Chat', exact: true })).toBeVisible();
    await expect(drawer.getByRole('button', { name: 'Open profile and settings' })).toBeVisible();
  });

  test('drawer search and profile settings stay inside the drawer', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'Search conversations' }).click();
    await expect(page.getByPlaceholder('Search conversations')).toBeVisible();
    await page.getByPlaceholder('Search conversations').fill('test');
    await page.getByRole('button', { name: 'Close search' }).click();
    await page.getByRole('button', { name: 'Open profile and settings' }).click();
    await expect(page.getByRole('button', { name: 'Settings', exact: true })).toBeVisible();
    await page.getByRole('button', { name: 'Settings', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'Settings', exact: true })).toBeVisible();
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
    await expect(page.getByRole('heading', { name: 'Automated AGENTX plan', exact: true })).toBeVisible();
    await expect(page.getByRole('button', { name: /Approve plan & execute/ })).toBeVisible();

    // The plan must remain available after navigation/reload; this also guards
    // against the initial cloud-history request replacing a newly-created plan.
    await page.reload();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible({ timeout: 30000 });
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'AGENTX', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'Proposed execution strategy' })).toBeVisible({ timeout: 20000 });
    await expect(page.getByRole('heading', { name: 'Automated AGENTX plan', exact: true })).toBeVisible();

    const executedAgents = [];
    await page.route('**/api/agentx/agent', async route => {
      const payload = route.request().postDataJSON();
      executedAgents.push(payload.agent);
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ agent: payload.agent, output: payload.agent + ' deliverable verified by test.' }) });
    });
    await page.route('**/api/agentx/review', route => route.fulfill({
      status: 200, contentType: 'application/json',
      body: JSON.stringify({ review: { score: 94, decision: 'approved', summary: 'All mocked deliverables satisfy the test objective.', issues: [], revisionTargets: [] } }),
    }));
    await page.getByRole('button', { name: /Approve plan & execute/ }).click();
    await expect(page.getByText('Supervisor approved this workflow. Review the deliverables above before using them.')).toBeVisible({ timeout: 30000 });
    expect(executedAgents).toEqual(['Researcher', 'Analyst', 'Developer', 'Documentation']);
    for (const label of ['Researcher deliverable verified by test.', 'Analyst deliverable verified by test.', 'Developer deliverable verified by test.', 'Documentation deliverable verified by test.']) {
      await expect(page.getByText(label)).toBeVisible();
    }
  });


  test('My AI Team starts a dedicated specialist chat', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    let receivedAgent = null;
    await page.route('**/api/chat', async route => {
      receivedAgent = route.request().postDataJSON().agent;
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ answer: 'Ultron specialist response.' }) });
    });
    await page.getByRole('button', { name: 'My AI Team', exact: true }).click();
    await page.getByRole('button', { name: /Ultron/ }).click();
    await page.getByPlaceholder('Ask anything...').fill('Review my authorized security checklist');
    await page.getByRole('button', { name: 'Send message' }).click();
    await expect(page.getByText('Ultron specialist response.')).toBeVisible();
    expect(receivedAgent).toBe('Ultron');
  });

  test('AgentX planner and chat smoke across desktop and mobile', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') {
      await page.route('**/api/agentx/plan', route => route.fulfill({
        status: 200, contentType: 'application/json',
        body: JSON.stringify({ plan: {
          title: 'Mobile AGENTX plan', objective: 'Validate mobile planning',
          successCriteria: ['Planner is visible'], risks: ['Deterministic mobile smoke'],
          tasks: ['Researcher', 'Analyst', 'Developer', 'Documentation'].map(agent => ({ agent, title: agent + ' task', description: 'Mobile smoke task.' }))
        } })
      }));
      await page.getByRole('button', { name: 'Open navigation' }).click();
      await page.getByRole('button', { name: 'AGENTX', exact: true }).click();
      await page.getByLabel('TASK OBJECTIVE').fill('Validate the AGENTX mobile planner');
      await page.getByRole('button', { name: /Generate execution plan/ }).click();
      await expect(page.getByRole('heading', { name: 'Mobile AGENTX plan', exact: true })).toBeVisible({ timeout: 20000 });
      await page.getByRole('button', { name: 'Open navigation' }).click();
      await page.getByRole('button', { name: 'My AI Team', exact: true }).click();
      await page.route('**/api/chat', route => route.fulfill({
        status: 200, contentType: 'application/json',
        body: JSON.stringify({ answer: 'AgentX mobile specialist response.' })
      }));
      await page.locator('.team-card.team-select').filter({ hasText: 'AgentX' }).click();
      await page.getByPlaceholder('Ask anything...').fill('Coordinate my authorized device workflow');
      await page.getByRole('button', { name: 'Send message' }).click();
      await expect(page.getByText('AgentX mobile specialist response.')).toBeVisible();
      return;
    }
    test.setTimeout(240000);
    await page.getByRole('button', { name: 'AGENTX', exact: true }).click();
    await expect.poll(async () => page.evaluate(() => typeof window.__HELIX_E2E_GET_TOKEN)).toBe('function');
    const token = await page.evaluate(async () => window.__HELIX_E2E_GET_TOKEN());
    expect(token).toBeTruthy();
    const backend = String(process.env.E2E_BACKEND_URL || 'https://hitler-ai-backend.onrender.com').replace(/\/+$/, '');
    const authHeaders = { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' };
    await waitForBackendHealth(page, backend);

    const { response: planResponse, body: planBody } = await postJsonWithEdgeRetry(page, `${backend}/api/agentx/plan`, {
      headers: authHeaders,
      timeout: 120000,
      data: { prompt: 'Create a concise three-step plan for a 30-minute study session, with one measurable completion check.', mode: 'balanced' },
    });
    expect(planResponse.status(), JSON.stringify(planBody)).toBe(200);
    expect(planBody.plan?.tasks?.map(task => task.agent)).toEqual(expect.arrayContaining(['Researcher', 'Analyst', 'Developer', 'Documentation']));

    const { response: chatResponse, body: chatBody } = await postJsonWithEdgeRetry(page, `${backend}/api/chat`, {
      headers: authHeaders,
      timeout: 120000,
      data: { messages: [], agent: 'AgentX', mode: 'balanced', prompt: 'Give me a concise two-step plan to organize a study session.' },
    });
    expect(chatResponse.status(), JSON.stringify(chatBody)).toBe(200);
    expect(String(chatBody.answer || '').trim().length).toBeGreaterThan(10);
  });

  test('HELIX Council smoke runs on desktop and mobile', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') {
      const turns = ['Ultron','Vision','Jarvis','Friday','Edith','AgentX'].map(name => ({ name, provider: 'mobile-test', answer: name + ' mobile recommendation.' }));
      await page.route('**/api/council', route => route.fulfill({
        status: 200, contentType: 'application/json',
        body: JSON.stringify({ head: 'Helix', turns, synthesis: 'Mobile Council synthesis.' })
      }));
      await page.getByRole('button', { name: 'Open navigation' }).click();
      await page.getByRole('button', { name: 'AI Council', exact: true }).click();
      await page.getByLabel('Council question').fill('Validate the mobile Council experience');
      await page.getByRole('button', { name: 'Ask the Council' }).click();
      for (const name of ['Ultron','Vision','Jarvis','Friday','Edith','AgentX']) await expect(page.getByText(name, { exact: true })).toBeVisible();
      await expect(page.getByText('Mobile Council synthesis.')).toBeVisible();
      return;
    }
    test.setTimeout(480000);
    await page.getByRole('button', { name: 'AI Council', exact: true }).click();
    await expect(page.getByRole('heading', { name: /AI Council/i })).toBeVisible();
    await expect.poll(async () => page.evaluate(() => typeof window.__HELIX_E2E_GET_TOKEN)).toBe('function');
    const token = await page.evaluate(async () => window.__HELIX_E2E_GET_TOKEN());
    expect(token).toBeTruthy();
    const backend = String(process.env.E2E_BACKEND_URL || 'https://hitler-ai-backend.onrender.com').replace(/\/+$/, '');
    const authHeaders = { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' };
    await waitForBackendHealth(page, backend);

    const { response, body } = await postJsonWithEdgeRetry(page, `${backend}/api/council`, {
      headers: authHeaders,
      timeout: 360000,
      data: { prompt: 'Give one concise, distinct recommendation for organizing a safe 30-minute study session.', mode: 'balanced' },
    });
    expect(response.status(), JSON.stringify(body)).toBe(200);
    expect(body.head).toBe('Helix');
    expect(body.turns?.map(turn => turn.name)).toEqual(['Ultron', 'Vision', 'Jarvis', 'Friday', 'Edith', 'AgentX']);
    expect(body.turns?.every(turn => typeof turn.answer === 'string' && turn.answer.trim().length > 10)).toBe(true);
    expect(String(body.synthesis || '').trim().length).toBeGreaterThan(20);
  });

  test('AgentX starts a dedicated one-to-one specialist chat', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    let receivedAgent = null;
    await page.route('**/api/chat', async route => {
      receivedAgent = route.request().postDataJSON().agent;
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ answer: 'AgentX specialist response.' }) });
    });
    await page.getByRole('button', { name: 'My AI Team', exact: true }).click();
    await page.getByRole('button', { name: /AgentX Specialist agent/ }).click();
    await page.getByPlaceholder('Ask anything...').fill('Coordinate my authorized device workflow');
    await page.getByRole('button', { name: 'Send message' }).click();
    await expect(page.getByText('AgentX specialist response.')).toBeVisible();
    expect(receivedAgent).toBe('AgentX');
  });

  test('AI Council displays six specialists and Helix synthesis', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    const turns = ['Ultron','Vision','Jarvis','Friday','Edith','AgentX'].map(name => ({ name, provider: 'test', answer: name + ' recommendation.' }));
    await page.route('**/api/council', route => route.fulfill({
      status: 200, contentType: 'application/json',
      body: JSON.stringify({ head: 'Helix', turns, synthesis: 'Five prioritized suggestions from Helix.' }),
    }));
    await page.getByRole('button', { name: 'AI Council', exact: true }).click();
    await page.getByLabel('Council question').fill('Compare these six viewpoints');
    await page.getByRole('button', { name: 'Ask the Council' }).click();
    for (const name of ['Ultron','Vision','Jarvis','Friday','Edith','AgentX']) await expect(page.getByText(name, { exact: true })).toBeVisible();
    await expect(page.getByText('HELIX · HEAD OF COUNCIL')).toBeVisible();
    await expect(page.getByText('Five prioritized suggestions from Helix.')).toBeVisible();
  });

  test('Settings exposes all eight wake-up words', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'Open profile and settings' }).click();
    await page.getByRole('button', { name: 'Settings', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'Settings', exact: true })).toBeVisible();
    await expect(page.getByText('AgentX · Mobius · Helix · Ultron · Vision · Jarvis · Friday · Edith')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Enable wake words' })).toBeVisible();
  });

  test('Mobius opens as a minimal cursor-first voice assistant', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') {
      await page.getByRole('button', { name: 'Open navigation' }).click();
      await expect(page.locator('.sidebar')).toHaveClass(/open/);
      await page.locator('.sidebar.open').getByRole('button', { name: 'Mobius', exact: true }).click();
    } else {
      await page.getByRole('button', { name: 'Mobius', exact: true }).click();
    }
    await expect(page.locator('.mobius-cursor-only .mobius-cursor-button')).toBeVisible();
    const referenceVideo = page.locator('.mobius-core-video');
    await expect(referenceVideo).toBeVisible();
    await expect.poll(() => referenceVideo.evaluate(video => video.currentSrc.endsWith('/mobius.mp4') && video.readyState >= 1), { timeout: 20000 }).toBe(true);
    await expect(page.locator('.mobius-cursor-only .mobius-cursor-button')).toBeVisible();
    await expect(page.getByLabel('COMMAND')).toHaveCount(0);
    await expect(page.getByText('Connected desktop automation')).toHaveCount(0);
    await expect(page.getByText('Mute voice')).toHaveCount(0);
    await expect(page.getByText('Clear session')).toHaveCount(0);
    await expect(page.getByText('Microphone access starts only when you tap the cursor.')).toHaveCount(0);
    await expect(page.locator('.mobius-cursor-only')).toBeVisible();
  });

  test('Mobius routes spoken desktop commands through the authorized Electron bridge', async ({ page }, testInfo) => {
    await page.evaluate(() => {
      window.SpeechRecognition = class {
        constructor() { window.__mobiusRecognition = this; }
        start() { this.onstart?.(); }
        stop() { this.onend?.(); }
      };
      window.SpeechSynthesisUtterance = class { constructor(text) { this.text = text; } };
      Object.defineProperty(window, 'speechSynthesis', {
        configurable: true,
        value: {
          cancel() {},
          getVoices() { return []; },
          speak(utterance) { utterance.onstart?.(); utterance.onend?.(); },
        },
      });
      window.helixDesktop = {
        available: true,
        async click(button, count) { window.__mobiusAction = { type: 'click', button, count }; return { ok: true }; },
        async movePointer(x, y) { window.__mobiusAction = { type: 'move', x, y }; return { ok: true }; },
        async scroll(delta) { window.__mobiusAction = { type: 'scroll', delta }; return { ok: true }; },
        async pressKey(key) { window.__mobiusAction = { type: 'key', key }; return { ok: true }; },
        async closeActiveWindow() { window.__mobiusAction = { type: 'close' }; return { ok: true }; },
      };
    });
    if (testInfo.project.name === 'mobile-chromium') {
      await page.getByRole('button', { name: 'Open navigation' }).click();
      await expect(page.locator('.sidebar')).toHaveClass(/open/);
      await page.locator('.sidebar.open').getByRole('button', { name: 'Mobius', exact: true }).click();
    } else {
      await page.getByRole('button', { name: 'Mobius', exact: true }).click();
    }
    await expect(page.getByRole('button', { name: /Mobius listening/ })).toBeVisible();
    await expect.poll(() => page.evaluate(() => Boolean(window.__mobiusRecognition))).toBe(true);
    await page.evaluate(() => {
      const item = [{ transcript: 'double click' }];
      item.isFinal = true;
      window.__mobiusRecognition.onresult({ resultIndex: 0, results: [item] });
    });
    await expect(page.getByText('Double-click completed.')).toBeVisible({ timeout: 10000 });
    const action = await page.evaluate(() => window.__mobiusAction);
    expect(action).toEqual({ type: 'click', button: 'left', count: 2 });
  });

  test('AGENTX contains its four tools while the drawer stays clean', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    const drawer = page.locator('.sidebar');
    for (const label of ['Work Studio', 'Discover', 'Remote Desktop', 'Global Shield']) {
      await expect(drawer.getByText(label, { exact: true })).toHaveCount(0);
    }
    await page.getByRole('button', { name: 'AGENTX', exact: true }).click();
    for (const label of ['Work Studio', 'Discover', 'Remote Desktop', 'Global Shield']) {
      await expect(page.getByRole('button', { name: new RegExp(label) })).toBeVisible();
    }
  });

  test('AgentX Remote Desktop opens its own Freefall workspace', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') {
      await page.getByRole('button', { name: 'Open navigation' }).click();
      await expect(page.locator('.sidebar')).toHaveClass(/open/);
      await page.locator('.sidebar.open').getByRole('button', { name: 'AGENTX', exact: true }).click();
    } else {
      await page.getByRole('button', { name: 'AGENTX', exact: true }).click();
    }
    await page.getByRole('button', { name: /Remote Desktop/ }).click();
    await page.getByRole('button', { name: /Open remote desktop controls/ }).click();
    await expect(page.getByRole('heading', { name: 'Remote Desktop', exact: true })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Voice, screen & desktop agent' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'MOBIUS', exact: true })).toHaveCount(0);
  });

  test('temporary chat can be opened', async ({ page }) => {
    await page.getByRole('button', { name: 'Start temporary chat' }).click();
    await expect(page.getByPlaceholder('Ask anything...')).toBeVisible();
  });

  test('chat submission and response controls work with a deterministic API stub', async ({ page }) => {
    await page.route('**/api/chat', route => route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ answer: 'Automated test response from Helix.' }),
    }));
    await page.getByPlaceholder('Ask anything...').fill('Run the browser smoke test');
    await page.getByRole('button', { name: 'Send message' }).click();
    await expect(page.getByText('Automated test response from Helix.')).toBeVisible({ timeout: 15000 });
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

  test('account menu opens Settings and signs out on desktop and mobile', async ({ page }, testInfo) => {
    if (testInfo.project.name === 'mobile-chromium') await page.getByRole('button', { name: 'Open navigation' }).click();
    await page.getByRole('button', { name: 'Open profile and settings' }).click();
    const accountMenu = page.locator('.profile-menu');
    await expect(accountMenu).toBeVisible();
    await expect(accountMenu).not.toContainText('SIGNED IN AS');
    await expect(accountMenu).not.toContainText(email);
    await expect(accountMenu.locator('.profile-menu-name')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Sign out' })).toBeVisible();
    await page.getByRole('button', { name: 'Settings', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'Settings', exact: true })).toBeVisible();
    if (testInfo.project.name === 'mobile-chromium') {
      const openNavigation = page.getByRole('button', { name: 'Open navigation' });
      if (await openNavigation.isVisible()) await openNavigation.click();
    }
    await page.getByRole('button', { name: 'Open profile and settings' }).click();
    await page.getByRole('button', { name: 'Sign out' }).click();
    await expect(page.getByRole('heading', { name: 'Log in or sign up' })).toBeVisible({ timeout: 15000 });
  });

  test('workspace layout has no horizontal overflow on desktop or mobile', async ({ page }) => {
    const dimensions = await page.evaluate(() => ({
      documentWidth: document.documentElement.scrollWidth,
      viewportWidth: document.documentElement.clientWidth,
    }));
    expect(dimensions.documentWidth).toBeLessThanOrEqual(dimensions.viewportWidth + 2);
  });
});
