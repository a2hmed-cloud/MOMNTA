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
- [x] Cloud Functions helper unit tests (`8/8` passing via `node --test functions/test/helpers.test.js`)
- [x] JVM unit tests (`PulseRankingEngineTest`, expanded `MomentaCoreDomainTest`, `RippleTreeEngineTest`, `NotificationIntelligenceTest`)
- [x] Fail-closed permanent signing + safe monotonic `versionCode` in `.github/workflows/android-build.yml`
- [x] Smart Link Gateway (`/web/`, Next.js 15.5.31) with `assetlinks.json`, SSR privacy-safe previews, `/api/apk/latest`, lockfile, and `5/5` helper tests
- [x] Root `README.md`, `docs/SIGNING_AND_UPDATES.md`, `web/README.md`, and updated audit/security/Firebase docs
- [ ] Push branch/changes to `https://github.com/a2hmed-cloud/MOMNTA` & confirm `DEBUG_KEYSTORE_BASE64` secret
- [ ] Deploy updated `firestore.indexes.json` (`rootMomentId` + `visibility`), `storage.rules`, and Cloud Functions (`firebase deploy --only functions`)
- [ ] Import `web/` into Vercel, configure env vars, attach optional custom domain, and verify App Links on device
- [ ] Inspect remote GitHub Actions run `52173471250` / artifact `18002020984` certificate baseline on GitHub
- [ ] Physical device verification (in-place update, App Links `verified`, FCM, Google Sign-In, Storage upload, Arabic RTL, tablet split panes)

## Major Product Experience Upgrade
- [x] **Priority 1 — Rich Ripple Exploration System:** Dual-mode `RippleExplorationScreen` (collapsible nested Thread view with hidden counts & pagination + pan/zoom spatial Mind Map with bezier edges and ancestor highlight), double-tap Thread -> Mind Map transition, `rootMomentId` lineage indexing
- [x] **Priority 2 — Intelligent User-Controlled Notifications:** `NotificationIntelligenceEngine` (weighted time-decayed signals, single `OPEN` ignored, quiet hours, grouping, deduplication, cooldowns, daily caps, descendant Ripple attribution), `NotificationPreferencesScreen` (7 categories, independent Push/In-App/Frequency/Priority), server-side `evaluateNotificationDeliveryPolicy` in `functions/src/helpers.ts` (`PulseRankingEngine` untouched)
- [x] **Priority 3 — Complete In-App Chat Experience:** 1:1 + Group conversations, sorted `memberNames` fix, unread badges, conversation search, auto-scroll, read receipts (`readByUids`), non-private Moment/Ripple sharing (`SharedMomentBubble` + picker), report/block hooks, loading/empty/error states
- [x] **Priority 4 — Dedicated Tablet Experience:** `MomentaWindowClass` (`COMPACT`/`MEDIUM`/`EXPANDED`), multi-column `LazyVerticalGrid` with `TabletMomentCard` on Pulse & Explore, two-pane Moment Detail, expanded split List-Detail Messages pane
- [x] **Image Presentation Refinement:** Uncropped `ContentScale.Fit` on theme-aware media backdrop + loading/error/retry states + full-screen pinch/pan `MomentImageViewerDialog` with readable caption overlay
- [x] **Login Hero & Mobile Detail Tabs:** Crisp unblurred `AuthWelcomeScreen` hero image (`ContentScale.Crop` + lower-32% bottom fade); segmented `Contributions` / `Ripples` / `History` tabs shared on mobile and tablet Moment Detail
- [x] **Three Complete Languages (`AUTO` / `ar-EG` / `ar` / `en`):** DataStore persistence, device-locale-only `AUTO` (no GPS), `ProvideMomentaLocale`, complete `values/`, `values-ar/`, and natural Egyptian `values-ar-rEG/` resources
- [x] **Complete Light Theme + Theme Selector:** Exact Warm Editorial Light palette + `SYSTEM` / `LIGHT` / `DARK` selector migrated across all Compose screens + reactive edge-to-edge bars
- [x] **Genuine End-to-End Encryption (`TINK_HPKE_V1`):** Google Tink `tink-android:1.24.0` (Apache-2.0) HPKE (RFC 9180) + Ed25519 + Android Keystore (`AndroidKeysetManager`), TOFU key-change warning banner, 60-digit safety number dialog, idempotent `clientMessageId` offline retry queue, `docs/E2EE_ARCHITECTURE.md`, and `MomentaE2eeTest` (10/10 invariants)
- [x] Updated `firestore.rules` (including `/users/{uid}/e2eDevices/{deviceId}`, ciphertext-only enforcement, and anti-downgrade) deployed live via `fax.DeployRules`; emulator test re-run pending `@firebase/rules-unit-testing` install

## Silent-Capable Automatic Update System
- [x] Static GitHub Pages manifest discovery (`update.json`, ETag conditional GET, 6-hour cooldown, once-per-session dedup, NO WorkManager polling/services/wake locks) + manual check in Settings
- [x] Resumable HTTPS APK downloader in `filesDir/updates/` with manual redirect-hop host allowlist validation, 250 MB cap, existing-APK SHA-256 reuse, and Wi-Fi default + mobile data toggle
- [x] Fail-closed pre-install verifier (`ApkSecurityVerifier`: exact size, streaming SHA-256, package match, anti-downgrade, dual cert pinning matching BOTH running app cert and pinned allowlist)
- [x] Native `PackageInstaller` silent-capable path (`USER_ACTION_NOT_REQUIRED` on API 31+, `setRequestUpdateOwnership(true)` on API 34+, honest eligibility evaluation, graceful `STATUS_PENDING_USER_ACTION` confirmation fallback)
- [x] Warm Editorial `UpdateSettingsCard` & non-blocking `UpdateReadyBanner` localized in `en`, `ar`, and `ar-EG`
- [x] `docs/update.json`, `scripts/generate_update_manifest.sh`, `.github/workflows/publish-update.yml`, `docs/AUTO_UPDATE_ARCHITECTURE.md`
- [x] `MomentaUpdateSystemTest` unit test suite covering manifest, URL/redirect, cooldown, network, cryptographic verification, silent eligibility matrix, and downloader reuse/cleanup
- [ ] Reconcile signing certificate SHA-256 discrepancy between local `debug.keystore` (`fa5a0ca1...`) and `.github/workflows/android-build.yml` (`05367dde...`) and set `MOMENTA_EXPECTED_CERT_SHA256`
- [ ] Enable GitHub Pages (`gh-pages` branch) and run physical-device verification checklist in `docs/AUTO_UPDATE_ARCHITECTURE.md`

## Chat UX, Social Actions, Content Deletion & Background FCM Fix
- [x] **Chat IME & Smart Scroll Fix:** Removed double IME inset (`Scaffold` `systemBars + displayCutout` + `consumeWindowInsets(innerPadding)`), anchored composer at bottom, added smart `isNearBottom` / unread jump-to-latest pill preserving reading position
- [x] **E2EE Chat Image & Voice Attachments:** `ChatMediaCrypto` (per-attachment AES-256-GCM + AAD bound to conversation/media/sender/kind; key+IV+caption wrapped inside Tink HPKE `cipherEnvelopes`), `ChatAudioRecorder` (32 kbps AAC/M4A <= 60s <= 360 KB), single-instance `ChatAudioPlayer`, Photo Picker preview/retry/fullscreen viewer, `/conversations/{id}/media/{mediaId}` rules
- [x] **Follow, Block/Unblock & Resonance Preservation:** `/follows/{followerId}_{targetId}` repository + Discover/Detail chips + `isNotBlocked` rules, consistent Block/Unblock toggles across Chat, Explore, and Detail, preserved MOMENTA **Resonated** (no duplicate Like button)
- [x] **Owner Deletion of Non-Archived Moments & Ripples:** Top-bar Delete + confirmation dialog in `MomentDetailScreen`, owned `/moments/{id}/media` cleanup, safe `remixCount - 1` rule & transaction, profile counter update
- [x] **Background & Closed-App FCM Pipeline:** Unique `msg_{safeMsgId}` notification doc IDs, `conversationId` + `momenta_messages` high-priority channel & privacy-redacted Android `notification` + `data` fallback in Cloud Functions, monochrome `ic_stat_momenta`, killed-state intent extra + deep-link routing in `MainActivity`
- [x] **Tests & Rules Deployment:** `ChatSocialDeleteAndFcmTest`, `functions/test/helpers.test.js` (`8/8` passing), `firestore.test.js` (`16/16` passing in Firestore Emulator), and `firestore.rules` deployed live via `fax.DeployRules`
- [ ] **External/Device Verification Pending:** Deploy `functions/` (`firebase deploy --only functions` on Blaze plan) and verify background/Doze FCM delivery and two-device E2EE photo/voice roundtrip on physical Android hardware
