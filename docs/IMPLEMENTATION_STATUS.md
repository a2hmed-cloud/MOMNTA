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
- Cloud Functions TypeScript scaffold (`/functions/src/index.ts`) + calm notification delivery policy (`evaluateNotificationDeliveryPolicy`)
- GitHub Actions workflow (`.github/workflows/android-build.yml`)
- **Major Product Experience Upgrade:**
  - Dual-mode Ripple Explorer (`RippleTreeEngine.kt`, `RippleExplorationScreen.kt`) with Thread & Mind Map + double-tap transition
  - Calm Notification Intelligence (`NotificationIntelligence.kt`, `NotificationPreferencesScreen.kt`, upgraded `NotificationsScreen.kt` & `MomentaMessagingService.kt`)
  - Completed Chat & Sharing (`ConversationScreen.kt`, `ConnectionsScreen.kt` with search, group chat, read receipts, Moment/Ripple sharing, report/block)
  - Dedicated Tablet layouts (`MomentaAdaptive.kt`, `TabletMomentCard`, Pulse/Explore multi-column grids, two-pane Moment Detail, split List-Detail Messages)
  - Uncropped `ContentScale.Fit` cover/contribution images + full-screen pinch/pan `MomentImageViewerDialog` with loading, error, and tap-to-retry states
  - Shared segmented `Contributions` / `Ripples` / `History` tabs on both mobile and tablet Moment Detail screens
  - Crisp, unblurred `AuthWelcomeScreen` architectural hero image (`ContentScale.Crop` + lower-32% bottom fade)
  - Complete **3-language experience** (`AUTO` device locale without GPS, `ar-EG` Egyptian Arabic, `ar` Standard Arabic, `en` English) via `ProvideMomentaLocale` + DataStore
  - Complete **Warm Editorial Light Theme** + **Theme Selector** (`SYSTEM` / `LIGHT` / `DARK`) across all screens + reactive edge-to-edge system bars
  - Genuine **End-to-End Encryption (`TINK_HPKE_V1`)** via Google Tink (`tink-android:1.24.0`, Apache-2.0): HPKE RFC 9180 + Ed25519 + Android Keystore (`AndroidKeysetManager`), TOFU key-change warning banner, 60-digit safety number verification dialog, idempotent `clientMessageId` offline/retry queue, redacted push previews (`docs/E2EE_ARCHITECTURE.md`)
  - **Silent-Capable Automatic Update System** (`core/update/`, `UpdateSection.kt`, `docs/update.json`, `scripts/generate_update_manifest.sh`, `.github/workflows/publish-update.yml`, `docs/AUTO_UPDATE_ARCHITECTURE.md`): GitHub Pages ETag discovery (6h cooldown, session dedup, zero polling/services), resumable HTTPS downloader with redirect allowlist, dual-pinned SHA-256 + signing cert + anti-downgrade verifier, native `PackageInstaller` (`USER_ACTION_NOT_REQUIRED` on API 31+ / `setRequestUpdateOwnership` on API 34+) with graceful confirmation fallback, and full `en`/`ar`/`ar-EG` UI
  - **Chat UX, E2EE Media, Social Actions, Deletion & Background FCM Upgrade:**
    - Single-IME bottom-anchored chat composer (`consumeWindowInsets` + smart `isNearBottom` / jump-to-latest pill)
    - Encrypted & plain chat Photo Picker images + AAC voice notes (`ChatMediaCrypto` AES-256-GCM + AAD wrapped in Tink HPKE, `ChatAudioRecorder`/`ChatAudioPlayer`, fullscreen zoomable viewer, retryable upload/load)
    - Follow/Unfollow (`/follows`), consistent Block/Unblock across Chat/Explore/Detail, and preserved MOMENTA **Resonated** interaction
    - Owner-only non-archived Moment & Ripple deletion (`deleteMoment` + media cleanup + safe `remixCount - 1` decrement + confirmation dialog)
    - High-priority FCM background dispatch (`functions/src/helpers.ts`, `functions/src/index.ts`, unique `msg_{safeMsgId}` notification docs, `momenta_messages` + `momenta_living_moments` channels, `ic_stat_momenta`, killed-state conversation deep links)

## Tested (Verified by Executed Commands)
- JVM Unit Tests (`:app:testDebugUnitTest`): **PASSED** (`PulseRankingEngineTest`, `MomentaCoreDomainTest`, `RippleTreeEngineTest`, `NotificationIntelligenceTest`, `MomentaE2eeTest`, `MomentaLocaleThemeTest`, `MomentaUpdateSystemTest`, `ChatSocialDeleteAndFcmTest`)
- Cloud Functions helper unit tests (`node --test functions/test/helpers.test.js`): **8/8 passing**
- Gradle Compilation & Debug APK Build (`compile_applet` and `:app:assembleDebug`): **PASSED**
- Firestore Security Rules Emulator Suite (`firebase emulators:exec --only firestore "node firestore.test.js"`): **16/16 passing** (including `/follows`, `/conversations/{id}/media`, `IMAGE`/`AUDIO` encrypted & plain messages, and `remixCount` decrement)
- Static security audit greps (`signInAnonymously`, `signInWithEmailAndPassword`, parameterless `FirebaseFirestore.getInstance()`, legacy hardcoded color tokens)

## Deployed (Live on Cloud Project `gen-lang-client-0450423666`)
- Firestore database `ai-studio-android-momenta-c9fa2329-bee4-4153-b93a-cc343d6e6358`
- Hardened `firestore.rules` (including `/users/{uid}/e2eDevices/{deviceId}`, `TINK_HPKE_V1` ciphertext-only messages, `/conversations/{id}/media`, `/follows`, `remixCount` decrement on Ripple delete, `rootMomentId`, `notificationPrefs`, `interestSignals` — deployed via `rpc_action` `fax.DeployRules`)
- Google Sign-In Auth provider & App Check config (`app/google-services.json`, `firebase_applet_config.xml`)

## Blocked (Requires External Configuration / Hardware)
- **Email/Password Auth & Password Recovery:** Not provisioned in AI Studio backend; prohibited in client code until manually enabled in Firebase Console.
- **Firebase Storage live uploads & `storage.rules` deployment:** Requires enabling Storage bucket in Firebase Console and deploying `storage.rules`.
- **Cloud Functions live deployment:** Requires Firebase Blaze plan + `firebase deploy --only functions` (updated `onNotificationCreated` and `buildSafeNotificationPayload` are in source/tests but not live-deployed).
- **FCM background/Doze & two-device E2EE media verification:** Requires physical Play-Services Android hardware + deployed `onNotificationCreated` Cloud Function.
- **GitHub Actions CI execution:** Local workspace has no `.git` remote; push to `https://github.com/a2hmed-cloud/MOMNTA` and add `GOOGLE_SERVICES_JSON_BASE64` secret.
- **Instrumented UI tests (`androidTest/`):** No Android emulator / ADB in this build container.
- **Self-update physical-device verification:** Silent vs confirmation `PackageInstaller` behavior, real resumable downloads, and `MY_PACKAGE_REPLACED` cleanup require physical Android 12–16 hardware.
- **Signing cert discrepancy:** Local `debug.keystore` (`fa5a0ca1...`) differs from `.github/workflows/android-build.yml` (`05367dde...`); reconcile to one permanent keystore before publishing updates.
- **Google Play policy caveat:** `REQUEST_INSTALL_PACKAGES` is restricted on Google Play; keep this self-updater strictly for GitHub Releases / sideloaded builds.
- **Composite Firestore indexes:** Add `firestore.indexes.json` / Console indexes as dataset grows.

## Planned (Roadmap Phase 5–6)
- Automated Storage Rules emulator tests
- Cloud Functions unit tests (`firebase-functions-test`)
- Signed-URL proxy Function for private Moment media
- Moderation review dashboard for `/reports`
- Performance profiling & Compose baseline profiles
- Production Play Store release signing & monitoring (Crashlytics/Analytics if approved)
