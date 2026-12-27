# MOMENTA — Product Requirements Document (PRD)

## Target Platform
Native Android (Kotlin, Jetpack Compose, Material 3 foundation with custom Warm Editorial design system). Backend: Firebase (Firestore Enterprise, Firebase Auth via Google Sign-In/Credential Manager, Firebase AI Logic, App Check).

## Core Domains & Requirements
- **Authentication & Onboarding:** Google Sign-In via Credential Manager (`GetSignInWithGoogleOption` + silent `GetGoogleIdOption`), profile setup with hybrid identity (Display Name / Pseudonym), interest selection, and first-class Arabic (RTL) / English (LTR) preference.
- **Moments (6 Types):** Expression, Question, Creation, Discovery, Challenge, Gathering.
- **Mixed Access:**
  - *Visibility:* `PUBLIC`, `CONNECTIONS`, `PRIVATE`, `INVITE_ONLY`
  - *Participation:* `OPEN`, `APPROVAL_REQUIRED`, `VIEW_ONLY`, `OWNER_AND_MODS`
- **Contributions:** Text, Structured Answer, Link, and Image references (Photo Picker). Each tracks author, parent Moment, content type, timestamp, and individual archive-consent state (`PENDING`, `APPROVED`, `DECLINED`).
- **Lifecycle:** `CREATED` -> `ACTIVE` -> `EVOLVING` -> `CLOSING` -> `ARCHIVED` (read-only).
- **Consent-Based Archiving:** Owner transitions Moment to `CLOSING` and triggers individual consent requests. Contributors independently approve or decline their own Contributions. Owners/moderators cannot override contributor consent.
- **Ripple Effect (Remix):** Creates a new independent Moment referencing `originMomentId`, `originOwnerId`, and `rippleGeneration`, inheriting no private content.
- **Pulse Discovery:** Three explainable channels (*For You*, *Around Interests*, *Unexpected*) scored by relevance, freshness, diversity, and meaningful participation—never controversy or raw time spent.
- **Connections & Messaging:** Connection requests, accepted connections, blocking (overrides connection permissions), reporting, and conversations independent of Moment lifecycle.
- **AI Assistance (Optional):** Provider-independent `MomentaAssistant` interface backed by Firebase AI Logic (`gemini-4-hydrogen` LOW with `gemini-3.5-flash-lite` MINIMAL failover) for Moment classification, creative prompts, and archive summaries. User confirms every action.
