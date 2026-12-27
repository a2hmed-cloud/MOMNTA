# MOMENTA — Android Architecture

## Pattern
Clean Architecture-aligned MVVM organized by feature and responsibility inside a single cohesive Android module (avoiding premature Gradle multi-module fragmentation):

```
app/src/main/java/com/example/
  core/
    common/        # AppLanguage, DateFormatters, Result helpers, AiContracts
    designsystem/  # Warm Editorial Theme, Typography, Components, BrandMark
    firebase/      # AppCheckInit, FirestoreErrorHandler, FirebaseConstants
    preferences/   # DataStore preferences (language, active draft state)
  domain/
    model/         # Moment, Contribution, UserProfile, Connection, Conversation, Archive
    ranking/       # Explainable PulseRankingEngine
  data/
    repository/    # Auth, Profile, Moment, Social, Messaging, Archive, AiAssistant repos
  ui/
    navigation/    # NavRoutes, MomentaAppShell (adaptive NavigationBar / NavigationRail)
    state/         # UiState sealed hierarchy
    screens/       # Auth, Onboarding, Pulse, Explore, Create, Detail, Ripple, Connections, Messaging, Notifications, Profile, Archive, Settings
  MainActivity.kt  # Edge-to-edge, AppCheck init, locale LayoutDirection, auth-gated root
```

## Dependency Injection Decision
The blueprint specifies Hilt; this AI Studio Android template uses AGP 9.1.1 / Kotlin 2.4.21 without Hilt pre-configured, and the Firestore lifecycle pattern mandates `key(uid) + viewModel(key = uid, factory = ...)` for strict per-account listener disposal. To keep builds deterministic and guarantee zero cross-account listener leaks, this implementation uses a typed `MomentaContainer` (manual AppContainer) + `viewModelFactory` builders scoped by authenticated `uid`.

## Firebase Integration & Environment Scope
- **Configured & Active:** Cloud Firestore (named DB from `R.string.firestore_database_id`), Firebase Auth (Google Sign-In via Credential Manager), Firebase AI Logic (`gemini-4-hydrogen` LOW / `gemini-3.5-flash-lite` MINIMAL), Firebase App Check (debug token persistence + reCAPTCHA release).
- **Documented for Manual Console Setup:** Firebase Storage (for uploading remote media binaries), Cloud Functions (server-side triggers, fan-out notifications, trusted archive consolidation jobs), FCM push notifications, and Email/Password Auth.
