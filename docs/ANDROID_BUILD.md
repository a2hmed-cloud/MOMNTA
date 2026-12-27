# MOMENTA — Android Build Guide

## Project Identity
- **App Name:** `MOMENTA` (`settings.gradle.kts` & `res/values/strings.xml`)
- **Application ID:** `com.aistudio.momenta.lvngmt`
- **Namespace:** `com.example` (intentional AI Studio separation; keeps `R` class and existing package structure intact without breaking `google-services.json` SHA-1/SHA-256 registration)
- **Min SDK:** `24` | **Target / Compile SDK:** `37`
- **Java / JDK:** Temurin OpenJDK `21` (bytecode target `11`)
- **Gradle Wrapper:** `9.3.1` | **AGP:** `9.1.1` | **Kotlin:** `2.4.21`

## Prerequisites
1. JDK 21 installed and available on `PATH`.
2. Android SDK installed with Platform 37 and Build Tools.
3. Valid `app/google-services.json` for `com.aistudio.momenta.lvngmt`.
4. `debug.keystore` at repository root (for `debugConfig` signing).

## Common Commands
```bash
# Run JVM unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Output path
ls -lh app/build/outputs/apk/debug/app-debug.apk
```

## Release Signing (Local)
Release builds read signing credentials solely from environment variables — never commit keystores or passwords:
- `KEYSTORE_PATH`
- `STORE_PASSWORD`
- `KEY_PASSWORD`
- Key alias: `upload`

```bash
./gradlew :app:assembleRelease
```
