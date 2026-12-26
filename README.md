# Helix — Master Intelligence Workspace

A React/Node.js web workspace and preserved Android/Flutter companion project, rebuilt from the supplied screen recordings and HUD references.

## Reference video features represented

The supplied 4-minute screen recording shows a dark mobile-first product with:
- Google/email sign-in and a multi-step account onboarding screen
- Home/Voice Assistant with animated intelligence orb
- Five-AI Council
- Plugins and Connectors catalog
- Remote Desktop setup screen
- Global Shield controls
- Capability Engines
- Explore & Studio workflow templates
- Library and workspace navigation

The web app preserves the neon HUD visual language and provides responsive desktop/mobile navigation. The video is treated as the product reference; platform-only features such as actual remote desktop control are not claimed as implemented by this web package.

## GPT-6.3 Astra provider (optional)

Helix includes an opt-in server-side GPT-6.3 Astra adapter through the OpenAI Responses API. Existing personas, AGENTX orchestration, Firebase authentication, local inference and other providers remain intact. See [GPT-6.3 Astra setup and platform scope](docs/GPT_6_3_ASTRA.md). Astra is not enabled by default; configure `AI_PROVIDER=astra` and a server-only `OPENAI_API_KEY` after reviewing API billing and running the tests.

## Stack

- React 18 + Vite + JavaScript
- Node.js 20 + Express API
- Firebase Authentication (Google popup, email/password sign-in, sign-up, password reset)
- Firebase Firestore named database for per-user conversations
- Google Cloud Run deployment
- Vertex AI Gemini via Application Default Credentials (no Gemini API key in browser)
- Optional Firebase Hosting and Vercel configurations
- Original Kotlin Android source preserved; Flutter companion retained
- Java 21 Spring Boot alternative retained

## Firebase project

- Project ID: `gen-lang-client-0422625744`
- Web app ID: `1:365675848704:web:f454074bef1569188ea4e5`
- Auth domain: `gen-lang-client-0422625744.firebaseapp.com`
- Storage bucket: `gen-lang-client-0422625744.firebasestorage.app`
- Messaging sender ID: `365675848704`
- Firestore database ID: `ai-studio-android-hitlerai-d5ec51c2-7788-41d2-b4d7-7d248c648e62`
- Firebase Hosting site ID: `gen-lang-client-0422625744-ef71f`

The Firebase Web config supplied by the project owner is included in `src/lib/firebase.js`. It is public client configuration; it is not a private key. Keep service-account JSON, OAuth client secrets and Gemini API keys out of the frontend and Git.

## 1. Firebase Console setup (required once)

Open https://console.firebase.google.com/project/gen-lang-client-0422625744

1. Authentication → Sign-in method → enable **Google** and **Email/Password**.
2. Authentication → Settings → Authorized domains → add the production domain(s), including the Cloud Run URL after first deployment and your Firebase Hosting/Vercel domains if used.
3. Confirm Firestore is provisioned with the named database above in the same project and deploy `firestore.rules`. The Mobius task-memory collection (`users/{uid}/mobiusTasks`) is owner-scoped by these rules; deploy the updated rules before expecting cross-device task sync.
4. If using phone authentication, enable Phone provider and configure reCAPTCHA / SMS regions and billing as Firebase requires. Phone sign-in is not implemented in this web build.
5. Review the OAuth consent screen and Google Cloud OAuth settings if prompted.

Google sign-in popup and email/password registration are implemented in the React login gate. Actual login requires the Console provider/domain settings above.

## 2. Local development

Requirements: Node.js 20+, npm.

```bash
cd HELIX
cp .env.example .env
npm install
npm run check
npm run dev
```

Open http://localhost:5173. The Vite development server proxies `/api` to Express on port 8787.

For Gemini Developer API mode, set `GEMINI_API_KEY` in `.env` (server only) and leave `AI_PROVIDER` unset or set it to `gemini-api`.

For Vertex AI mode locally, authenticate with Google Cloud ADC:

```bash
gcloud auth application-default login
gcloud config set project gen-lang-client-0422625744
```

Then set `AI_PROVIDER=vertex`, `GOOGLE_CLOUD_PROJECT=gen-lang-client-0422625744`, `VERTEX_LOCATION=asia-south1`, and `VERTEX_MODEL=gemini-2.5-flash`.

## 3. Google Cloud / Cloud Run deployment

### One-time prerequisites

Use an account with permission to enable APIs, create service accounts, grant IAM roles, and deploy Cloud Run. Ensure billing is enabled on the project.

```bash
gcloud auth login
gcloud config set project gen-lang-client-0422625744
bash scripts/setup-gcp-iam.sh
```

The setup script enables Cloud Run, Cloud Build, Artifact Registry, Vertex AI, Secret Manager, Identity Toolkit and Firestore APIs. It creates the `hitler-ai-runtime` service account and grants Vertex AI User and Datastore User roles.

If the service account already exists, the create step is tolerated. Verify its IAM roles in IAM & Admin.

### Deploy

```bash
bash scripts/deploy-gcp.sh
```

This builds the container using Cloud Build and deploys the `hitler-ai` service to `asia-south1`, configured for Vertex AI. The service is publicly reachable at the HTTP layer because Firebase Authentication gates the workspace UI; protect any additional API routes before exposing privileged operations. Cloud Run uses its runtime service account and ADC to call Vertex AI—no API key is embedded in the container.

After deployment:
- Copy the Cloud Run URL.
- Add it to Firebase Authentication → Authorized domains (hostname only).
- Open the URL and test Google sign-in and email registration.
- Verify `/api/health` returns `{ "ok": true, ... }`.
- Send a test prompt and confirm the response is generated through Vertex AI.
- Check Cloud Run logs if Vertex AI returns permission, model availability, quota or region errors.

### Region/model availability

This configuration defaults to `asia-south1` and `gemini-2.5-flash`. If that model is unavailable for Vertex AI in the selected region/project, change `VERTEX_LOCATION` and/or `VERTEX_MODEL` to a currently supported combination for your Google Cloud project.

## 4. Google Cloud IAM / GitHub Actions

A GitHub Actions workflow is included at `.github/workflows/deploy-cloud-run.yml`. It uses Workload Identity Federation; it intentionally does not store a service-account JSON key in GitHub.

Before enabling it:
1. Create a Workload Identity Pool and GitHub OIDC provider in Google Cloud IAM.
2. Grant the federated principal `roles/iam.workloadIdentityUser` on a dedicated deploy service account.
3. Grant the deploy service account Cloud Run Admin, Service Account User on the runtime identity, and required Cloud Build/Artifact Registry permissions.
4. Add GitHub Actions secrets:
   - `GCP_WORKLOAD_IDENTITY_PROVIDER`: full provider resource name
   - `GCP_DEPLOY_SERVICE_ACCOUNT`: deploy service-account email
5. Push to `main` or manually run the workflow.

The workflow is a template until those WIF resources and secrets are configured.

## 5. Firebase Hosting alternative

Firebase Hosting config and target mapping are included:

```bash
npm install
npm run build
npm install -g firebase-tools
firebase login
firebase use gen-lang-client-0422625744
firebase deploy --only hosting:gen-lang-client-0422625744-ef71f
```

Firebase Hosting serves the static React frontend. The Express/Vertex API still needs Cloud Run; set the frontend API base URL / rewrite proxy to the deployed Cloud Run service if you choose Firebase Hosting rather than serving frontend and API together on Cloud Run.

## 6. Vercel alternative

`vercel.json` is retained. Vercel can host the React frontend and serverless API, but Vertex AI server-side calls require Google credentials/WIF setup for Vercel. Cloud Run is the recommended GCP deployment for the supplied project.

## 7. Flutter and Android

- `android-source/` preserves the supplied native Kotlin project and Firebase config.
- `flutter_companion/` contains the Flutter companion setup and Firebase initialization.
- Flutter setup:

```bash
cd flutter_companion
dart pub global activate flutterfire_cli
flutter pub get
flutterfire configure --project=gen-lang-client-0422625744
```

If installing Kotlin and Flutter Android apps side by side, register a separate Android app ID in Firebase for the Flutter client.

## 8. Security notes

- Firebase Web API key is public app configuration, not an authentication secret. Apply HTTP referrer restrictions in Google Cloud Credentials.
- Never commit `.env`, service-account JSON, OAuth client secrets, or private keys.
- The earlier supplied screen recording visibly includes password entry. Change that Google account password immediately if it was real, and enable MFA.
- Firestore rules are default-deny except explicitly scoped user-owned documents. Do not loosen rules to bypass permission errors.
- Cloud Run and Vercel API endpoints verify Firebase ID tokens with Firebase Admin before accepting chat and council requests. Add request rate limits, quotas and abuse monitoring before a public launch.

## AGENTX — supervised multi-agent execution

AGENTX extends the existing Helix workspace; it does not replace the product name, Five-AI Council, specialist personas, Firebase project, or deployment hostname.

The web workspace adds a stateful workflow with:
1. **Planner / Head** — decomposes a user objective into a four-stage plan and success criteria.
2. **Researcher** — organizes information supplied in the task context and clearly labels assumptions and unknowns.
3. **Analyst** — evaluates evidence, options, dependencies, risks and trade-offs.
4. **Developer** — designs an implementation and may generate code artifacts, but does not execute code or deploy.
5. **Documentation** — assembles the work into a structured deliverable.
6. **Supervisor** — scores completeness and quality, then approves or routes work for revision.

The plan must be explicitly approved by the user before the specialists run. Workflows can be paused and resumed between agent stages; each result and status is saved to **users/{uid}/agentTasks/{taskId}** in the named Firestore database. The Vercel and Express APIs verify Firebase ID tokens for the AGENTX endpoints.

**Current execution boundary:** AGENTX currently coordinates model-generated planning and content. It does not browse live websites, execute generated code, access a desktop, send communications, make purchases, deploy services, or modify external systems. Research output must distinguish model knowledge and supplied context from externally verified facts. Add approved connectors and sandbox execution only as separately permissioned capabilities.

API endpoints:
- **POST /api/agentx/plan**
- **POST /api/agentx/agent**
- **POST /api/agentx/review**

See **docs/AGENTX_ARCHITECTURE.md** for architecture, workflow states, data model and safety boundaries.

## Browser website screen vision

The Mobius Control website includes browser-native screen sharing and one-frame AI visual analysis. Users explicitly choose a tab/window/screen through the browser permission dialog; only a still frame is sent to the authenticated `/api/vision` endpoint when the user presses Analyze. The backend supports configured Gemini, OpenAI, OpenRouter, or Anthropic vision models. No model API key is exposed to the browser, and the web page does not automate operating-system input.

See [docs/FREEFALL_INTEGRATION.md](docs/FREEFALL_INTEGRATION.md) for browser and desktop setup details.

## Freefall desktop computer-use bridge

Mobius Control now includes an optional [Freefall](https://github.com/walidboulanouar/freefall) integration through its authenticated local MCP-over-HTTP interface. It can check the desktop connection, request a screen observation, submit a dry-run task and stop a running task. The Freefall client remains a separately installed desktop companion; it is not bundled into this repository.

See [docs/FREEFALL_INTEGRATION.md](docs/FREEFALL_INTEGRATION.md) for Windows, macOS and Linux setup. The MCP endpoint must remain bound to `127.0.0.1`; its bearer token stays in the Electron main process environment and is not exposed to the browser renderer. Helix hard-codes task previews to `dry-run` and does not enable Freefall Drive mode.

Freefall currently targets desktop macOS, Windows and Linux. Android continues to support the existing browser voice and camera hand-tracking experience, but this Freefall integration does not provide Android operating-system control.

## API

- `GET /api/health`
- `POST /api/chat` — `{ "prompt": "...", "agent": "Jarvis", "mode": "balanced", "messages": [] }`
- `POST /api/council` — `{ "prompt": "...", "mode": "deep" }`

## Validation status

Source files and deployment templates are included. You must run `npm install`, `npm run check`, `npm run build`, Firebase provider setup and the Cloud Run deployment in your Google Cloud account. This environment cannot authenticate to your Google account, enable project APIs, verify billing, or deploy into your cloud project. No successful live deployment or real account sign-in is claimed by this ZIP.

## 7. Native desktop installers (Windows, macOS, Linux)

An Electron desktop shell is included in `desktop/`. It opens the deployed cloud workspace in a native app window and reuses the same Firebase login and Cloud Run API. It is a cloud-connected desktop client, not an offline AI runtime.

First deploy the web app and confirm its URL. Update `DEFAULT_APP_URL` in `desktop/main.cjs` if your production URL differs, then run `npm install`.

Build on each target OS:

```bash
npm run desktop:mac    # .dmg + .zip (macOS)
npm run desktop:win    # .exe installer (Windows)
npm run desktop:linux  # .AppImage (Linux)
```

Output: `release/`. See `DESKTOP_APPS.md` for signing, cross-build and staging details. Installers are build configurations, not prebuilt binaries; macOS signing/notarization and Windows code signing require the respective publisher credentials.


## GPT-6.3 Astra backend

The backend supports GPT-6.3 Astra through the OpenAI Responses API while preserving the existing Vertex AI and Gemini provider paths. Set these variables in the server deployment environment (Cloud Run or Vercel), never in `VITE_*` variables or browser code:

```env
AI_PROVIDER=astra
OPENAI_API_KEY=your_server_side_secret
OPENAI_BASE_URL=https://api.openai.com/v1
ASTRA_MODEL=gpt-6.3-astra
ASTRA_REASONING_EFFORT=medium
ASTRA_MAX_OUTPUT_TOKENS=4096
AI_REQUEST_TIMEOUT_MS=90000
AI_REQUESTS_PER_MINUTE=20
```

Supported reasoning effort values are `low`, `medium`, `high`, `xhigh`, and `max`. Astra requests use the Responses API and do not send sampling temperature parameters. The server exposes `GET /api/ai/status` to report the configured provider/model and whether the required server-side credential is present; it never returns the key.

After setting environment variables, redeploy the backend and verify:
1. `GET /api/health` reports `ai.provider: "astra"`.
2. `GET /api/ai/status` reports `ready: true`.
3. Sign in and send a short prompt through `POST /api/chat`.
4. Test Five-AI Council and the AGENTX plan → approval → specialist → review flow.

OpenAI API access and ChatGPT subscriptions are billed separately. The per-instance request cap is a basic safeguard; use a shared rate-limit store and per-user token/cost budgets before scaling to multiple server instances. Keep Firebase authentication enabled. Never commit a real API key or service-account credential.
## Android phone-hosted AI server

The feature branch includes a Termux setup for running Qwen3.5 4B locally on an Android phone, with the existing Express API and a Cloudflare Tunnel for authenticated remote access. See [docs/MOBILE_HOSTED_SERVER.md](docs/MOBILE_HOSTED_SERVER.md) for the exact setup, Firebase Admin credential handling, remote tunnel configuration, and Vercel frontend connection steps. This is an optional mobile-hosted deployment; it does not change the production branch.
