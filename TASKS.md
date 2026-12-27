# MOMENTA — Implementation Tracker (`TASKS.md`)

## Completed & Verified
- [x] Firebase backend provisioned (`firestore`, `ai_logic`, `app_check`, Google Sign-In)
- [x] Project identity updated (`com.aistudio.momenta.lvngmt`, `MOMENTA`)
- [x] Brand assets & custom adaptive launcher icon (`ic_momenta_symbol`, Warm Editorial photography, density PNG/round fallbacks)
- [x] Bundled Latin (`Playfair Display`, `Plus Jakarta Sans`) and Arabic (`Amiri`, `Cairo`) fonts with full RTL/LTR switching
- [x] Phase 0 documentation (`docs/*.md`: Vision, PRD, Brand, Design System, Architecture, Data Model, Security, Roadmap, Testing)
- [x] `firebase-blueprint.json`, `firebase.json` (single named database), and hardened `firestore.rules`
- [x] Security rules verified against local Firestore emulator (`firestore.test.js`: 7/7 passed) and deployed live via `DeployRules`
- [x] Warm Editorial Compose Design System & adaptive `NavigationBar` / `NavigationRail` shell
- [x] AuthWelcome (Google Sign-In via Credential Manager), Hybrid Identity Onboarding, Pulse (3 explainable channels), Explore, Create Moment & Ripple/Remix, Moment Detail, Contribution Composer (Text, Structured Answer, Link, Photo Picker), Consent-Based Archiving workflow, Connections/Requests/Blocking/Reporting, Lifecycle-independent Messaging, Notifications, Profile, Settings & Privacy
- [x] Provider-independent optional AI Assistant (`MomentaAssistant`) wired via Firebase AI Logic (`gemini-4-hydrogen` LOW / `gemini-3.5-flash-lite` MINIMAL) with App Check
- [x] Debug build succeeded (`compile_applet`) and JVM unit tests passed (`:app:testDebugUnitTest`)

## Pending External / Manual Firebase Console Configuration
- **Firebase Storage:** Configure a Storage bucket in the Firebase Console to upload Photo Picker media across devices (currently Photo Picker attaches local URI references cleanly).
- **Cloud Functions for Firebase:** Deploy trusted multi-document workflows (server-side archive finalization, push notification fan-out, invite lookup).
- **Firebase Cloud Messaging (FCM):** Enable push delivery and register device tokens.
- **Email/Password Authentication:** Optional console toggle — Google Sign-In via Credential Manager is currently active.

## Known Limitations / Architectural Notes
- **DI Strategy:** Manual typed `MomentaContainer` (AppContainer) + `viewModel(key = uid, factory = ...)` is used instead of Hilt annotation processing to preserve clean multi-account listener scoping on AGP 9.1.1 / Kotlin 2.4.21.
- **Offline / Quota:** Firestore operations use `ServerTimestampBehavior.ESTIMATE`, structured `handleFirestoreError`, and `Result<T>` mutation handling so errors surface cleanly in UI state.
