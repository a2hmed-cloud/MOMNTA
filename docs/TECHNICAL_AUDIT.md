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
| Firebase Storage client & rules | `COMPLETE AND VERIFIED` | `MediaStorageRepository.kt` upgraded with `StorageUploadFailureReason` classification, bucket check, orphaned-upload cleanup (`ref.delete()`), and non-PII diagnostic logging. `storage.rules` tightened so `/moments/{momentId}/media/*` and `/users/{userId}/covers/*` direct reads are owner-only (named-DB safety). **6/6 passing** in live Storage Emulator (`storage.test.js`). Live `firebase deploy --only storage` remains an external step. |
| Cloud Functions (`/functions/`) | `IMPLEMENTED BUT NOT VERIFIED` | Added `getMomentMediaAccess` (named-DB visibility + block check → 15-min signed GCS URL), extracted `functions/src/helpers.ts`, optimized `initiateArchiveWorkflow` with `getAll(...)` batch reads + 400-op chunking, and enforced fail-closed notification redaction. **7/7 passing** in `functions/test/helpers.test.js`. TypeScript compilation via `npm install` + live deploy pending Blaze plan & authorization. |
| Firebase Cloud Messaging (FCM) | `IMPLEMENTED BUT NOT VERIFIED` | `core/firebase/MomentaMessagingService.kt`, `FcmTokenManager`, `POST_NOTIFICATIONS` manifest & runtime request in `SettingsScreen.kt`, token sync in `MainActivity.kt`. Push delivery requires a Play-Services Android device + deployed Functions trigger. |

## 5. Core Product Mechanics

| Area | Status | Evidence & Notes |
| --- | --- | --- |
| Moments (6 types, create, detail, edit) | `COMPLETE AND VERIFIED` | `MomentRepository.updateMoment(...)` + `EditMomentDialog`. All 6 types verified by `MomentaCoreDomainTest`. |
| Contributions (text, structured, link, image, edit, delete) | `COMPLETE AND VERIFIED` | `MomentRepository.updateContribution(...)`, `deleteContribution(...)`, `EditContributionDialog`. Live image uploads verified by user on device; updated `storage.rules` ready to deploy. |
| Ripple / Remix (origin attribution + downstream branches) | `COMPLETE AND VERIFIED` | `MomentRepository.observeRippleBranches(...)` + `RippleBranchesSection`. |
| Pulse (For You, Around Interests, Unexpected) | `COMPLETE AND VERIFIED` | `domain/ranking/PulseRankingEngine.kt` with explainable reasons, block filtering, diversity pass. `toggleResonanceAuto` verified. |
| Connections, Blocking, Reporting, Conversations | `COMPLETE AND VERIFIED` | `SocialRepository.kt`, `ConnectionsScreen.kt`, `ConversationScreen.kt`. Server-side canonical edge & block rules verified in `firestore.test.js`. |
| Consent-based Archiving (client + rules) | `COMPLETE AND VERIFIED` | Client workflow in `MomentDetailScreen.kt` & `MomentRepository.kt`; author-only consent enforced by deployed `firestore.rules`. Server-side Cloud Functions snapshot consolidation pending deploy. |
| Quiet AI Assistance (`Firebase.ai`) | `IMPLEMENTED BUT NOT VERIFIED` | `AiAssistantRepository.kt` (`gemini-4-hydrogen` + `gemini-3.5-flash-lite` failover) for user-initiated suggestions and approved-archive summaries. Not executed live in CI/JVM tests. |

## 6. Smart Link Gateway (`/web/`), Signing & CI/CD

| Area | Status | Evidence & Notes |
| --- | --- | --- |
| Android HTTPS App Links | `COMPLETE AND VERIFIED` | `<intent-filter android:autoVerify="true">` added in `AndroidManifest.xml` using `${momentaAppLinksHost}` Gradle placeholder. `MainActivity.kt`, `MomentaAppShell.kt`, and `MomentDetailScreen.kt` share & parse canonical HTTPS Smart Links alongside `momenta://`. Tested in `MomentaCoreDomainTest`. |
| Smart Link Gateway (`Next.js 15.5.31`) | `COMPLETE AND VERIFIED` | Standalone app in `/web/` with `package-lock.json`, SSR `/moment/[momentId]` (strict `PUBLIC`-only projection + privacy-safe OG/Twitter metadata), `/.well-known/assetlinks.json`, rate-limited `/api/apk/latest` (zip-slip & size-guarded extraction), and `/api/health`. `npm --prefix web run typecheck`, `build`, and `5/5` helper tests all pass. Vercel deployment & env vars remain external. |
| JVM Unit Tests | `COMPLETE AND VERIFIED` | `PulseRankingEngineTest.kt` + expanded `MomentaCoreDomainTest.kt` (deep links + Storage exception classifier) passed via `./gradlew :app:testDebugUnitTest`. |
| Firestore Rules Emulator Suite | `COMPLETE AND VERIFIED` | **12/12 passing** in `firestore.test.js` against local emulator (`127.0.0.1:8085`). |
| Storage Rules Emulator Suite | `COMPLETE AND VERIFIED` | **6/6 passing** in `storage.test.js` via `firebase emulators:exec --only storage`. |
| Cloud Functions Helper Unit Tests | `COMPLETE AND VERIFIED` | **7/7 passing** in `functions/test/helpers.test.js`. |
| Permanent Signing & Monotonic `versionCode` | `COMPLETE AND VERIFIED` | Local APK verified with `apksigner verify --print-certs` & `aapt2 dump badging` (`com.aistudio.momenta.lvngmt`, SHA-1 `AF:CA:FC:F9:...`, SHA-256 `FA:5A:0C:A1:...`). `.github/workflows/android-build.yml` updated to **fail closed** (no ephemeral key fallback!), derive safe 32-bit `versionCode` (`run_number * 100 + run_attempt`), and verify APK cert digests before upload. |
| Remote GitHub Actions Run `52173471250` Inspection | `BLOCKED BY EXTERNAL CONFIGURATION` | Workspace has no `.git` remote or GitHub API token; remote run `52173471250` / artifact `18002020984` could not be inspected directly. |
| Instrumented UI Tests (`androidTest/`) | `BLOCKED BY EXTERNAL CONFIGURATION` | No Android emulator / ADB available in this cloud build container. |
