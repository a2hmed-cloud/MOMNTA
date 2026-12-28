# MOMENTA — Permanent Signing & In-Place Update Guide

Installing a new APK **over an existing MOMENTA installation** without uninstalling requires **both** invariants to remain identical across every build:

1. **Same `applicationId`:** `com.aistudio.momenta.lvngmt` (keep `namespace = "com.example"` unchanged).
2. **Same signing certificate** (debug builds signed with the permanent debug keystore; future release builds signed with a dedicated permanent upload/release keystore).
3. **Strictly increasing 32-bit `versionCode`** (`1 <= versionCode <= 2,147,483,647`).

---

## Verified Permanent Debug Signing Baseline

> Fingerprints below are **public verification digests**, not secret key material. Never commit passwords, `.jks` private keys, or raw tokens.

| Field | Verified Value |
| --- | --- |
| Package / `applicationId` | `com.aistudio.momenta.lvngmt` |
| Keystore Alias | `androiddebugkey` |
| Certificate DN | `CN=Android Debug, O=Android, C=US` |
| Validity | `Sat Dec 26 20:09:23 UTC 2026` → `Thu May 14 20:09:23 UTC 2054` |
| **SHA-1** | `AF:CA:FC:F9:85:CB:3C:4E:57:A5:B4:4E:08:CB:24:52:CC:0E:43:25` |
| **SHA-256** | `FA:5A:0C:A1:9B:70:0F:07:B8:FE:88:7B:EA:6D:10:D4:9F:52:A0:99:85:4E:00:F0:AD:9E:5C:7B:6C:46:4B:C8` |
| Firebase `google-services.json` hash match | `afcafcf985cb3c4e57a5b44e08cb2452cc0e4325` (exact match) |

Verified locally via Android SDK `apksigner verify --print-certs` and `aapt2 dump badging` on `app/build/outputs/apk/debug/app-debug.apk`.

---

## Automatic Versioning in CI

Android `versionCode` is a **signed 32-bit integer** (maximum `2,147,483,647`). Raw GitHub Actions `GITHUB_RUN_ID` values (for example `52173471250`) **overflow `Int.MAX_VALUE`** and break Gradle/Android packaging.

Therefore, `.github/workflows/android-build.yml` derives a safe, strictly monotonic `versionCode`:

```bash
VERSION_CODE=$(( GITHUB_RUN_NUMBER * 100 + GITHUB_RUN_ATTEMPT ))
```

- Supports over 21 million workflow runs and up to 99 reruns per run while staying strictly monotonic.
- Passed into Gradle via `-PMOMENTA_VERSION_CODE=${VERSION_CODE}` and `-PMOMENTA_VERSION_NAME=1.0.${GITHUB_RUN_NUMBER}`.
- Local developer builds default cleanly to `versionCode = 1`, `versionName = "1.0"`.

---

## Fail-Closed CI Signing Enforcement

`.github/workflows/android-build.yml` **no longer generates ephemeral replacement keystores**:

1. Restores `debug.keystore` from GitHub Secret `DEBUG_KEYSTORE_BASE64` (preferred), existing repo `debug.keystore`, or repo `debug.keystore.base64`.
2. **Fails immediately** if no persistent keystore is available.
3. Runs `aapt2 dump badging` and `apksigner verify --print-certs` on the compiled APK and **fails the workflow** if:
   - `applicationId` != `com.aistudio.momenta.lvngmt`
   - `versionCode` != expected CI `VERSION_CODE`
   - `SHA-1` != `AF:CA:FC:F9:85:CB:3C:4E:57:A5:B4:4E:08:CB:24:52:CC:0E:43:25`
   - `SHA-256` != `FA:5A:0C:A1:9B:70:0F:07:B8:FE:88:7B:EA:6D:10:D4:9F:52:A0:99:85:4E:00:F0:AD:9E:5C:7B:6C:46:4B:C8`

### Required GitHub Actions Secrets
- `GOOGLE_SERVICES_JSON_BASE64` — base64-encoded contents of `app/google-services.json`
- `DEBUG_KEYSTORE_BASE64` — base64-encoded contents of the approved `debug.keystore` (matching baseline SHA-1/SHA-256 above)
- Optional (for tagged production releases only): `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`

### Remote Baseline Verification Caveat & Discrepancy Alert
This cloud workspace has **no `.git` remote or GitHub API token**, so the previously published GitHub Actions run (`52173471250`) and artifact (`18002020984`) could **not** be downloaded or inspected directly here.

> **IMPORTANT:** `.github/workflows/android-build.yml` currently pins SHA-1 `61001ab8b190ecb0916a2b1c922507ddf39b833d` / SHA-256 `05367ddeef5aeb757b3912534c4913e77f57767a4b0a52f42d01c0f99a2d8dfc`, which differs from the local workspace `debug.keystore` and `app/google-services.json` baseline (`AF:CA:FC:F9...` / `FA:5A:0C:A1...`). Confirm which single permanent keystore matches your installed devices before publishing self-updates. See `docs/AUTO_UPDATE_ARCHITECTURE.md` for full pre-install verification details and Google Play policy notes.

