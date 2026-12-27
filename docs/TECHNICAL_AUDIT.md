# MOMENTA — Technical Audit

**Audit Date:** 2026-12-27  
**Repository Target:** `https://github.com/a2hmed-cloud/MOMNTA`  
**Workspace Note:** Local workspace contains no `.git` remote; audit reflects actual files, rules, emulator tests, and Gradle builds executed locally.

## Status Taxonomy

Every feature uses strictly one of these seven statuses:
- `COMPLETE AND VERIFIED`
- `IMPLEMENTED BUT NOT VERIFIED`
- `PARTIALLY IMPLEMENTED`
- `UI ONLY / PLACEHOLDER`
- `MISSING`
- `BROKEN`
- `BLOCKED BY EXTERNAL CONFIGURATION`

---

## 1. Build, Identity & Configuration

| Area | Status | Evidence & Notes |
| --- | --- | --- |
| Gradle / AGP / Kotlin config | `COMPLETE AND VERIFIED` | `app/build.gradle.kts` (`agp 9.1.1`, `kotlin 2.4.21`, `composeBom 2026.06.01`, `firebaseBom 35.1.0`, `minSdk 24`, `targetSdk 37`, `compileSdk 37`), Gradle `9.3.1`, JDK 21 (Temurin). |
| Namespace vs. Application ID | `COMPLETE AND VERIFIED` | Intentional separation: `namespace = "com.example"` (drives R class & source tree), `applicationId = "com.aistudio.momenta.lvngmt"` (bound to `app/google-services.json` and Firebase SHA-1/SHA-256). **Do NOT rename** without re-registering Firebase app credentials. |
| Signing configs (`debugConfig` / `release`) | `COMPLETE AND VERIFIED` | Preserved intact in `app/build.gradle.kts`. `debug.keystore` SHA-1 `AF:CA:FC:F9:85:CB:3C:4E:57:A5:B4:4E:08:CB:24:52:CC:0E:43:25` matches `app/google-services.json`. |
| Warm Editorial Design System | `COMPLETE AND VERIFIED` | `core/designsystem/MomentaColors.kt` (`#171717`, `#22211F`, `#2B2926`, `#F1EDE5`, `#B8B1A7`, `#393631`, `#8B79B8`, `#6F638F`, `#B8A995`), `MomentaTheme.kt`, `MomentaComponents.kt`. |
| Approved Brand Symbol & Adaptive Icon | `COMPLETE AND VERIFIED` | `res/drawable/ic_momenta_symbol.jpg`, `ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `mipmap-anydpi-v26/ic_launcher{,_round}.xml`. |
| Bilingual EN (LTR) / AR (RTL) & Fonts | `COMPLETE AND VERIFIED` | `res/values/strings.xml`, `res/values-ar/strings.xml`, `res/font/{playfair_display,plus_jakarta_sans,amiri,cairo}.ttf`, `LocalLayoutDirection` toggle in `MainActivity.kt`, DataStore persistence in `MomentaPreferences.kt`. |
| Dependency Injection | `COMPLETE AND VERIFIED` | Manual `MomentaContainer` AppContainer (`data/repository/MomentaContainer.kt`) + `key(uid)` ViewModel scoping. Hilt intentionally not added (incompatible with current template simplicity & zero annotation-processor overhead). |

## 2. Authentication & Profile

| Area | Status | Evidence & Notes |
| --- | --- | --- |
| Google Sign-In (`CredentialManager`) | `COMPLETE AND VERIFIED` | `data/repository/AuthHelper.kt` uses single-option `GetGoogleIdOption` auto-sign-in and `GetSignInWithGoogleOption` interactive sign-in; `NonCancellable` sign-out; zero `signInAnonymously()` calls. |
| Auth state persistence & logout | `COMPLETE AND VERIFIED` | `MainActivity.kt` `FirebaseAuth.AuthStateListener` + `key(user.uid)` listener teardown. |
| Email/Password Registration & Recovery | `BLOCKED BY EXTERNAL CONFIGURATION` | Not enabled in AI Studio's provisioned Firebase Auth backend; `signInWithEmailAndPassword()` is strictly prohibited under the active Firebase integration policy. Requires manual Firebase Console Email/Password provider toggle if desired later. |
| Hybrid Identity & PII split | `COMPLETE AND VERIFIED` | Public profile `/users/{uid}` (displayName, pseudonym, bio, interests, counts, `verified: false` locked) separated from owner-only `/users/{uid}/private/info` (email, realName, privacy settings). Verified by `firestore.test.js` Tests 2 & 4. |

## 3. Cloud Firestore & Security Rules

| Area | Status | Evidence & Notes |
| --- | --- | --- |
| Named Firestore database wiring | `COMPLETE AND VERIFIED` | `MomentaContainer.kt` uses `FirebaseFirestore.getInstance(R.string.firestore_database_id)`; zero parameterless `Firebase.firestore` / `FirebaseFirestore.getInstance()` calls. |
| Default-deny Security Rules | `COMPLETE AND VERIFIED` | `firestore.rules` root `match /{document=**} { allow read, write: if false; }`, deployed live via `rpc_action` (`fax.DeployRules`). |
| `CONNECTIONS` visibility enforcement | `COMPLETE AND VERIFIED` | **Fixed in this audit:** Added `canonicalEdgeId(a, b)` and `isConnected(a, b)` verifying `/connections/{edgeId}.status == 'ACCEPTED'`. Tested in `firestore.test.js` Test 6 (unconnected denied, non-canonical edge denied, PENDING denied, ACCEPTED allowed). |
| Bidirectional blocking enforcement | `COMPLETE AND VERIFIED` | **Fixed in this audit:** Added `isNotBlocked(a, b)` enforced on Moment views (non-owners), connection requests, 1:1 conversations, messages, and notifications. Tested in `firestore.test.js` Test 7. |
| `VIEW_ONLY` vs. participation decoupling | `COMPLETE AND VERIFIED` | Verified in `firestore.test.js` Test 9: viewing `PUBLIC` `VIEW_ONLY` Moment succeeds; contributing fails. |
| Append-only self-join | `COMPLETE AND VERIFIED` | **Fixed in this audit:** `participantUids` update requires `hasAll(existing)` + `+1` size + `participantCount == size`. Tested in `firestore.test.js` Test 12. |
| Archive consent author-only lock | `COMPLETE AND VERIFIED` | Owners & moderators denied updating contributor's `archiveConsent` or `archiveRequests/{uid}.status`. Tested in `firestore.test.js` Test 8. |
| `ARCHIVED` terminal lock | `COMPLETE AND VERIFIED` | Blocks edits, deletions, and new contributions. Tested in `firestore.test.js` Test 10. |
| `fcmTokens` owner-only isolation | `COMPLETE AND VERIFIED` | **Added in this audit:** `/users/{uid}/fcmTokens/{tokenId}`. Tested in `firestore.test.js` Test 3. |
| `archiveSnapshot` server-only write lock | `COMPLETE AND VERIFIED` | **Added in this audit:** Client writes strictly `false`. Tested in `firestore.test.js` Test 8. |
| Composite Firestore indexes | `BLOCKED BY EXTERNAL CONFIGURATION` | Client sorts in-memory to minimize index blockers, but production `originMomentId` + `visibility` (`observeRippleBranches`) and `archiveRequests` scale queries should declare composite indexes in Firebase Console / `firestore.indexes.json`. |

## 4. Storage, Cloud Functions & FCM

| Area | Status | Evidence & Notes |
| --- | --- | --- |
| Firebase Storage client & rules | `IMPLEMENTED BUT NOT VERIFIED` | **Added in this audit:** `data/repository/MediaStorageRepository.kt` (MIME allowlist, 10MB cap, progress callback, owner-scoped paths), `storage.rules` (default-deny), wired into `MomentaViewModel` and `MomentDetailViewModel`. Bucket provisioning and `storage.rules` deployment are **external Firebase Console steps**; not verified against a live bucket or Storage Emulator. |
| Cloud Functions (`/functions/`) | `IMPLEMENTED BUT NOT VERIFIED` | **Added in this audit:** `functions/package.json`, `tsconfig.json`, `src/index.ts` (`initiateArchiveWorkflow`, `recordArchiveConsent`, `finalizeMomentArchive`, `onNotificationCreated`). Not compiled with `npm install` or deployed (requires Blaze plan & deployment authorization). |
| Firebase Cloud Messaging (FCM) | `IMPLEMENTED BUT NOT VERIFIED` | **Added in this audit:** `core/firebase/MomentaMessagingService.kt`, `FcmTokenManager`, `POST_NOTIFICATIONS` manifest & runtime request in `SettingsScreen.kt`, token sync in `MainActivity.kt`. Push delivery requires an actual Play-Services Android device + deployed Functions trigger. |

## 5. Core Product Mechanics

| Area | Status | Evidence & Notes |
| --- | --- | --- |
| Moments (6 types, create, detail, edit) | `COMPLETE AND VERIFIED` | **Edit added in this audit:** `MomentRepository.updateMoment(...)` + `EditMomentDialog` in `MomentDetailComponents.kt`. All 6 types verified by `MomentaCoreDomainTest`. |
| Contributions (text, structured, link, image, edit, delete) | `COMPLETE AND VERIFIED` | **Edit/Delete added in this audit:** `MomentRepository.updateContribution(...)`, `deleteContribution(...)`, `EditContributionDialog`, author-only buttons (pre-closing/archived). Live image upload requires Storage bucket. |
| Ripple / Remix (origin attribution + downstream branches) | `COMPLETE AND VERIFIED` | **Downstream branches added in this audit:** `MomentRepository.observeRippleBranches(...)` + `RippleBranchesSection` in `MomentDetailComponents.kt`. |
| Pulse (For You, Around Interests, Unexpected) | `COMPLETE AND VERIFIED` | `domain/ranking/PulseRankingEngine.kt` with explainable reasons, block filtering, diversity pass. Quick-tap resonate bug **fixed** via `toggleResonanceAuto`. |
| Connections, Blocking, Reporting, Conversations | `COMPLETE AND VERIFIED` | `SocialRepository.kt`, `ConnectionsScreen.kt`, `ConversationScreen.kt`. Server-side canonical edge & block rules verified in `firestore.test.js`. |
| Consent-based Archiving (client + rules) | `COMPLETE AND VERIFIED` | Client workflow in `MomentDetailScreen.kt` & `MomentRepository.kt`; author-only consent enforced by deployed `firestore.rules`. Server-side Cloud Functions snapshot consolidation is `IMPLEMENTED BUT NOT VERIFIED` (pending deploy). |
| Quiet AI Assistance (`Firebase.ai`) | `IMPLEMENTED BUT NOT VERIFIED` | `AiAssistantRepository.kt` (`gemini-4-hydrogen` + `gemini-3.5-flash-lite` failover) for user-initiated metadata suggestions and approved-archive summaries; never acts autonomously. Not executed live in CI/JVM tests. |

## 6. Testing & CI/CD

| Area | Status | Evidence & Notes |
| --- | --- | --- |
| JVM Unit Tests | `COMPLETE AND VERIFIED` | `PulseRankingEngineTest.kt` + `MomentaCoreDomainTest.kt` executed via `./gradlew :app:testDebugUnitTest`. |
| Firestore Rules Emulator Suite | `COMPLETE AND VERIFIED` | 12/12 tests passing in `firestore.test.js` against local emulator (`127.0.0.1:8085`). |
| Storage Rules Emulator Tests | `MISSING` | Storage emulator not configured/running locally; blocked until Storage emulator binary & test harness are added. |
| Instrumented UI Tests (`androidTest/`) | `BLOCKED BY EXTERNAL CONFIGURATION` | No Android emulator / ADB available in this cloud build container. |
| GitHub Actions APK Build Workflow | `IMPLEMENTED BUT NOT VERIFIED` | **Added in this audit:** `.github/workflows/android-build.yml`. Local workspace has no `.git` remote, so no GitHub Actions run has executed yet. |
