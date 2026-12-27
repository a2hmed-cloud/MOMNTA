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

## Phase 6 — Production Readiness
- [x] Expanded Firestore Rules emulator suite (`12/12` passing)
- [x] JVM unit tests (`PulseRankingEngineTest`, `MomentaCoreDomainTest`)
- [x] GitHub Actions debug APK & optional release workflow (`.github/workflows/android-build.yml`)
- [x] Audit, Build, Firebase, and GitHub Actions documentation
- [ ] Push to `https://github.com/a2hmed-cloud/MOMNTA` & configure `GOOGLE_SERVICES_JSON_BASE64` secret
- [ ] Storage Rules emulator tests & Cloud Functions unit tests
- [ ] Live Storage bucket & Cloud Functions deployment
- [ ] Physical device verification (FCM, Google Sign-In, Storage upload, Arabic RTL)
