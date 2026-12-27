# MOMENTA — Implementation Status

This document strictly separates **Implemented**, **Tested**, **Deployed**, **Blocked**, and **Planned** items so progress claims always match verified evidence.

## Implemented (Source Exists in Repo)
- Warm Editorial Compose Design System (`MomentaColors`, `MomentaTheme`, `MomentaComponents`)
- Bilingual EN (LTR) / AR (RTL) with bundled Google Fonts (`Playfair Display`, `Plus Jakarta Sans`, `Amiri`, `Cairo`)
- Google Sign-In via Jetpack `CredentialManager` (`AuthHelper.kt`) & `key(uid)` session isolation
- Hybrid Identity onboarding & PII split (`/users/{uid}` + `/users/{uid}/private/info`)
- Living Moments engine (6 types, Mixed Access, 5-stage lifecycle, create, edit, view, deep links)
- Contributions (text, structured answer, link, image via Photo Picker, author-only edit & delete)
- Ripple / Remix (origin attribution, generation count, downstream `RippleBranchesSection`)
- Pulse discovery (3 channels, explainable ranking, diversity pass, block filtering, `toggleResonanceAuto`)
- Connections (canonical edge IDs, request/accept/remove), bidirectional blocking, confidential reports, lifecycle-independent conversations
- Consent-based archiving UI + Firestore Rules + `archiveSnapshot` schema
- Quiet user-initiated AI assistance (`Firebase.ai` metadata suggestions & approved-only archive summary)
- Firebase Storage client (`MediaStorageRepository.kt`) & `storage.rules`
- Firebase Cloud Messaging (`MomentaMessagingService.kt`, `FcmTokenManager`, API 33+ runtime permission)
- Cloud Functions TypeScript scaffold (`/functions/src/index.ts`)
- GitHub Actions workflow (`.github/workflows/android-build.yml`)

## Tested (Verified by Executed Commands)
- Firestore Security Rules Emulator Suite (`firestore.test.js`): **12/12 passing**
- JVM Unit Tests (`:app:testDebugUnitTest`): `PulseRankingEngineTest`, `MomentaCoreDomainTest` (re-verified at end of turn)
- Gradle Compilation & Debug APK Build (`compile_applet` and `:app:assembleDebug` — re-verified at end of turn)
- Static security audit greps (`signInAnonymously`, `signInWithEmailAndPassword`, parameterless `FirebaseFirestore.getInstance()`)

## Deployed (Live on Cloud Project `gen-lang-client-0450423666`)
- Firestore database `ai-studio-android-momenta-c9fa2329-bee4-4153-b93a-cc343d6e6358`
- Hardened `firestore.rules` (deployed via `rpc_action` `fax.DeployRules`)
- Google Sign-In Auth provider & App Check config (`app/google-services.json`, `firebase_applet_config.xml`)

## Blocked (Requires External Configuration / Hardware)
- **Email/Password Auth & Password Recovery:** Not provisioned in AI Studio backend; prohibited in client code until manually enabled in Firebase Console.
- **Firebase Storage live uploads & `storage.rules` deployment:** Requires enabling Storage bucket in Firebase Console and deploying `storage.rules`.
- **Cloud Functions live deployment:** Requires Firebase Blaze plan + `firebase deploy --only functions`.
- **FCM live push delivery verification:** Requires Play-Services Android device + deployed `onNotificationCreated` Cloud Function.
- **GitHub Actions CI execution:** Local workspace has no `.git` remote; push to `https://github.com/a2hmed-cloud/MOMNTA` and add `GOOGLE_SERVICES_JSON_BASE64` secret.
- **Instrumented UI tests (`androidTest/`):** No Android emulator / ADB in this build container.
- **Composite Firestore indexes:** Add `firestore.indexes.json` / Console indexes as dataset grows.

## Planned (Roadmap Phase 5–6)
- Automated Storage Rules emulator tests
- Cloud Functions unit tests (`firebase-functions-test`)
- Signed-URL proxy Function for private Moment media
- Moderation review dashboard for `/reports`
- Performance profiling & Compose baseline profiles
- Production Play Store release signing & monitoring (Crashlytics/Analytics if approved)
