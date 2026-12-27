# MOMENTA — GitHub Actions Automated APK Builds

**Workflow file:** `.github/workflows/android-build.yml`

## Current Execution Status
- Workflow YAML has been **created locally**.
- **NOT yet executed on GitHub** because this container workspace has no `.git` remote attached.

## Triggers
- `push` to `main`
- `push` tags matching `v*` (triggers optional signed release job)
- `pull_request` targeting `main`
- Manual execution via `workflow_dispatch`

## Required GitHub Repository Secrets
Navigate to **GitHub Repository -> Settings -> Secrets and variables -> Actions**:

| Secret | Required? | Purpose |
| --- | --- | --- |
| `GOOGLE_SERVICES_JSON_BASE64` | **Yes** (if `app/google-services.json` is not tracked in Git) | Base64-encoded contents of `app/google-services.json`. Never printed in logs. |
| `DEBUG_KEYSTORE_BASE64` | Optional | Base64-encoded `debug.keystore` to match your registered Firebase Auth SHA-1. If omitted, CI generates an ephemeral debug keystore solely for signing the artifact. |
| `RELEASE_KEYSTORE_BASE64` | Optional (tags `v*` only) | Base64-encoded upload keystore (`my-upload-key.jks`). |
| `STORE_PASSWORD` | Optional (tags `v*` only) | Keystore password. |
| `KEY_PASSWORD` | Optional (tags `v*` only) | Upload key password. |

Generate a base64 string locally:
```bash
base64 -w 0 app/google-services.json
```

## Artifacts
- **Debug APK Artifact Name:** `MOMENTA-debug-APK`
- **Source Output Path:** `app/build/outputs/apk/debug/app-debug.apk`
- **Retention:** 14 days
- **Download Location:** `GitHub -> Repository -> Actions -> Successful workflow run -> Artifacts`
- **Release APK (tags only, when signing secrets set):** `MOMENTA-release-APK` (30-day retention)

## Security Design
- Least-privilege `permissions: contents: read`
- Zero secret echoing in logs
- Temporary release keystore deleted in `if: always()` cleanup step
- Fails fast with an actionable error message if `google-services.json` is missing
