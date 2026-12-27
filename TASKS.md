# MOMENTA — Roadmap & Task Tracker

Aligned strictly to the approved MOMENTA development roadmap (`Phase 0 -> Phase 6`).  
Statuses distinguish **Done & Verified**, **Implemented (External Deploy/Test Pending)**, **Blocked**, and **Planned**.

## Phase 0 — Foundation
- [x] Product Vision, PRD, Brand Guidelines, Design System docs
- [x] Warm Editorial Compose tokens & bilingual fonts (`Playfair Display`, `Plus Jakarta Sans`, `Amiri`, `Cairo`)
- [x] Approved interconnected violet/cyan brand symbol & custom adaptive launcher icon
- [x] Firebase project provisioned (`gen-lang-client-0450423666`) & named Firestore DB wired
- [x] Default-deny `firestore.rules` + `firebase-blueprint.json`
- [x] Technical Audit (`docs/TECHNICAL_AUDIT.md`) & Security Model (`docs/SECURITY_MODEL.md`)

## Phase 1 — Core Platform
- [x] Google Sign-In via Jetpack `CredentialManager` & `key(uid)` session lifecycle
- [x] Hybrid Identity onboarding & PII split (`/users/{uid}` + `/users/{uid}/private/info`)
- [x] Living Moments engine (6 types, Mixed Access, lifecycle, create, detail, edit)
- [x] Contributions (text, structured answer, link, image picker, author-only edit & delete)
- [~] Firebase Storage media uploads (`MediaStorageRepository.kt` + `storage.rules` implemented; bucket provisioning & deployment pending)
- [!] Email/Password auth & password recovery (BLOCKED — disabled in AI Studio backend; requires manual Console toggle)

## Phase 2 — Social Mechanics
- [x] Connections (canonical edge IDs, request/accept/remove)
- [x] Resonated (`toggleResonanceAuto` fix), Joined (append-only rule), Saved Moments
- [x] Ripple / Remix (origin attribution, multi-generation lineage, downstream `RippleBranchesSection`)
- [x] Lifecycle-independent Conversations & Messages (`memberUids` isolation)

## Phase 3 — Discovery
- [x] Pulse with 3 channels (`For You`, `Around Interests`, `Unexpected`)
- [x] Explainable ranking & diversity pass (`PulseRankingEngine`)
- [x] Explore search & Moment-type filtering respecting visibility & blocks
- [!] Composite Firestore indexes for production scale (documented in `docs/FIREBASE_SETUP.md`)

## Phase 4 — Trust and Archive
- [x] 5-stage Lifecycle (`CREATED -> ACTIVE -> EVOLVING -> CLOSING -> ARCHIVED`)
- [x] Individual contributor archive consent lock (enforced in `firestore.rules` & tested in emulator)
- [x] Bidirectional blocking enforced on Moments, connections, DMs, and notifications
- [x] Confidential safety reports (`/reports`)
- [~] Trusted Cloud Functions archive snapshot (`functions/src/index.ts` implemented; deploy pending Blaze plan)
- [ ] Admin moderation review tool for `/reports`

## Phase 5 — Intelligence and Polish
- [~] Quiet user-initiated AI assistance (`Firebase.ai` metadata suggestions & approved-only archive summary; live integration not CI-tested)
- [~] Firebase Cloud Messaging (`MomentaMessagingService.kt`, privacy-safe previews, API 33+ runtime permission; live push test requires device + deployed Function)
- [x] Arabic RTL / English LTR switching with DataStore persistence
- [x] Accessibility (`48.dp` targets, content descriptions, `testTag` hooks)
- [ ] Performance profiling & Compose baseline profiles

## Phase 6 — Production Readiness & Smart Link Gateway
- [x] Expanded Firestore Rules emulator suite (`12/12` passing)
- [x] Storage Rules emulator suite (`6/6` passing via `firebase emulators:exec --only storage`)
- [x] Cloud Functions helper unit tests (`7/7` passing via `node --test functions/test/helpers.test.js`)
- [x] JVM unit tests (`PulseRankingEngineTest`, expanded `MomentaCoreDomainTest`)
- [x] Fail-closed permanent signing + safe monotonic `versionCode` in `.github/workflows/android-build.yml`
- [x] Smart Link Gateway (`/web/`, Next.js 15.5.31) with `assetlinks.json`, SSR privacy-safe previews, `/api/apk/latest`, lockfile, and `5/5` helper tests
- [x] Root `README.md`, `docs/SIGNING_AND_UPDATES.md`, `web/README.md`, and updated audit/security/Firebase docs
- [ ] Push branch/changes to `https://github.com/a2hmed-cloud/MOMNTA` & confirm `DEBUG_KEYSTORE_BASE64` secret
- [ ] Deploy tightened `storage.rules` (`firebase deploy --only storage`) and Cloud Functions (`firebase deploy --only functions`)
- [ ] Import `web/` into Vercel, configure env vars, attach optional custom domain, and verify App Links on device
- [ ] Inspect remote GitHub Actions run `52173471250` / artifact `18002020984` certificate baseline on GitHub
- [ ] Physical device verification (in-place update, App Links `verified`, FCM, Google Sign-In, Storage upload, Arabic RTL)
