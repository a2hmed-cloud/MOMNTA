# MOMENTA Smart Link Gateway (`/web/`)

Supporting **Next.js 15 App Router** web service deployed on **Vercel** for:

1. **Dynamic Public Moment Previews** (`/moment/[momentId]`) with Open Graph & Twitter/X metadata, bilingual EN (LTR) / AR (RTL), and strict privacy gating (`PUBLIC` only; non-public Moments return a privacy-safe screen with zero restricted data in HTML or metadata).
2. **Android App Links Verification** (`/.well-known/assetlinks.json`) serving `com.aistudio.momenta.lvngmt` and the approved SHA-256 certificate fingerprint(s).
3. **Secure Latest Debug APK Downloads** (`/api/apk/latest`) proxying the latest successful, unexpired `MOMENTA-debug-APK` artifact from GitHub Actions without exposing any GitHub token to browsers.

> The native Android app in the repository root remains MOMENTA's primary product.

---

## Vercel Deployment (Monorepo Setup)

1. Go to **Vercel → Add New → Project** and import `a2hmed-cloud/MOMNTA`.
2. Configure:
   - **Framework Preset:** `Next.js`
   - **Root Directory:** `web`
   - **Production Branch:** `main`
   - **Install Command:** `npm install` (auto-detected)
   - **Build Command:** `npm run build` (auto-detected)
3. Add the environment variables below under **Project Settings → Environment Variables**.
4. Deploy.

---

## Environment Variables

Copy `web/.env.example` as a reference. Never commit `.env.local` or secrets.

| Variable | Required | Exposure | Purpose |
| --- | --- | --- | --- |
| `NEXT_PUBLIC_SITE_URL` | **Yes** | Public | Canonical HTTPS origin (e.g. `https://momenta-gateway.vercel.app`). Single source of truth for OG URLs, canonical tags, and App Links. |
| `FIREBASE_PROJECT_ID` | **Yes** | Server-only | `gen-lang-client-0450423666` |
| `FIREBASE_DATABASE_ID` | **Yes** | Server-only | `ai-studio-android-momenta-c9fa2329-bee4-4153-b93a-cc343d6e6358` |
| `FIREBASE_SERVICE_ACCOUNT_JSON_BASE64` | **Yes** (Option A) | Server-only | Base64-encoded Firebase Admin service account JSON (read access to Firestore). |
| `FIREBASE_CLIENT_EMAIL` / `FIREBASE_PRIVATE_KEY` | Alternative (Option B) | Server-only | Individual Admin SDK credentials if not using the base64 JSON variable. |
| `GITHUB_ACTIONS_TOKEN` | **Yes** (for APK downloads) | Server-only | Fine-grained GitHub PAT scoped **only** to `a2hmed-cloud/MOMNTA` with **Actions: Read-only**. |
| `GITHUB_REPO_OWNER` | Optional | Server-only | Defaults to `a2hmed-cloud`. |
| `GITHUB_REPO_NAME` | Optional | Server-only | Defaults to `MOMNTA`. |
| `GITHUB_WORKFLOW_FILE` | Optional | Server-only | Defaults to `android-build.yml`. |
| `GITHUB_WORKFLOW_BRANCH` | Optional | Server-only | Defaults to `main`. |
| `GITHUB_ARTIFACT_NAME` | Optional | Server-only | Defaults to `MOMENTA-debug-APK`. |
| `ANDROID_PACKAGE_NAME` | Optional | Server-only | Defaults to `com.aistudio.momenta.lvngmt`. |
| `ANDROID_DEBUG_SHA256` | Optional | Server-only | Defaults to verified baseline `FA:5A:0C:A1:9B:70:0F:07:B8:FE:88:7B:EA:6D:10:D4:9F:52:A0:99:85:4E:00:F0:AD:9E:5C:7B:6C:46:4B:C8`. |
| `ANDROID_RELEASE_SHA256` | Optional (later) | Server-only | Add your production release / Play App Signing SHA-256 when ready. |

---

## Custom Domain & Android App Links Verification

1. Attach your domain in **Vercel → Settings → Domains** and add the DNS `CNAME` / `A` record shown by Vercel.
2. Update `NEXT_PUBLIC_SITE_URL` in Vercel to `https://your-domain.com` and redeploy.
3. Set the GitHub repository variable `MOMENTA_APP_LINKS_HOST` to `your-domain.com` (without `https://`) so Android builds inject the matching host into `AndroidManifest.xml` and `BuildConfig.APP_LINKS_BASE_URL`.
4. Verify Digital Asset Links returns `200 OK` with `application/json`:
   ```bash
   curl -i https://your-domain.com/.well-known/assetlinks.json
   ```
5. Verify on a connected Android device:
   ```bash
   adb shell pm get-app-links com.aistudio.momenta.lvngmt
   ```
   Expected state: `verified` for your configured host.

---

## Local Verification

```bash
npm --prefix web install
npm --prefix web test
NODE_ENV=production npm --prefix web run typecheck
NODE_ENV=production npm --prefix web run build
```

## Endpoints

- `GET /` — Warm Editorial landing page with EN/AR toggle and live Debug APK build status
- `GET /moment/[momentId]` — SSR public Moment preview (privacy-safe restricted screen for non-public Moments)
- `GET /.well-known/assetlinks.json` — Android Digital Asset Links verification JSON
- `GET /api/apk/latest` — Rate-limited binary download of the latest verified Debug APK
- `GET /api/apk/latest?meta=1` — Non-secret JSON metadata for the latest Debug APK artifact
- `GET /api/health` — Non-secret readiness check
