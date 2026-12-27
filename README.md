# MOMENTA

**Every Moment Becomes Something More.**  
*The Social Network of Living Moments.*

MOMENTA is a native Android social platform built with **Kotlin**, **Jetpack Compose**, **MVVM**, and **Firebase**. This repository also contains the supporting **Smart Link Gateway** web app (`/web/`) deployed on Vercel for public Moment previews, Android App Links verification, and authenticated latest Debug APK downloads.

> The Android application remains the primary product. The website in `/web/` is strictly a supporting gateway — never a replacement.

---

## Repository Structure

```
.
├── app/                     # Native Android app (Kotlin + Jetpack Compose)
├── functions/               # Firebase Cloud Functions v2 (TypeScript)
├── web/                     # Supporting Smart Link Gateway (Next.js 15 App Router, Vercel)
├── docs/                    # Architecture, security, signing, Firebase, and audit docs
├── .github/workflows/       # GitHub Actions CI (permanent signing + monotonic versionCode)
├── firestore.rules          # Default-deny Firestore Security Rules (named database)
├── firestore.test.js        # Firestore Rules Emulator test suite (12/12 passing)
├── storage.rules            # Default-deny Storage Rules (owner-scoped + named-DB protection)
├── storage.test.js          # Storage Rules Emulator test suite (6/6 passing)
├── firebase.json            # Firebase config targeting MOMENTA's named database
└── TASKS.md                 # Evidence-based roadmap tracker
```

---

## Core Product Identity (Locked)

- **Six Moment types:** Expression, Question, Creation, Discovery, Challenge, Gathering
- **Contributions inside Moments** & **Ripple / Remix** independent branching
- **Pulse channels:** For You, Around Interests, Unexpected
- **Interactions:** Resonated, Joined, Contributed, Remixed, Saved
- **Hybrid Identity** & PII split (`/users/{uid}` vs `/users/{uid}/private/info`)
- **Mixed Access:** decoupled visibility and participation permissions
- **5-stage Lifecycle:** Created → Active → Evolving → Closing → Archived
- **Individual Archive Consent:** owners & moderators cannot override contributors
- **Arabic (RTL) & English (LTR)** with Warm Editorial design tokens

---

## Quick Verification Commands

### Android (Debug Build & JVM Tests)
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

### Firestore & Storage Security Rules (Emulator)
```bash
# Firestore rules (requires emulator on 127.0.0.1:8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js

# Storage rules
firebase emulators:exec --only storage --project gen-lang-client-0450423666 "node --test storage.test.js"
```

### Cloud Functions Helpers
```bash
node --test functions/test/helpers.test.js
```

### Smart Link Gateway (`/web/`)
```bash
npm --prefix web install
npm --prefix web test
NODE_ENV=production npm --prefix web run typecheck
NODE_ENV=production npm --prefix web run build
```

---

## Key Guides

- [docs/SIGNING_AND_UPDATES.md](docs/SIGNING_AND_UPDATES.md) — Permanent signing certificate, SHA-1/SHA-256 baseline, monotonic `versionCode`, and in-place updates
- [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md) — Storage, Cloud Functions (`getMomentMediaAccess`), FCM, and composite indexes
- [docs/SECURITY_MODEL.md](docs/SECURITY_MODEL.md) — Default-deny rules, named-DB media isolation, and Smart Link privacy invariants
- [docs/TECHNICAL_AUDIT.md](docs/TECHNICAL_AUDIT.md) — Evidence-based audit status table
- [web/README.md](web/README.md) — Vercel deployment, environment variables, custom domain, and App Links verification
