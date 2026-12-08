# Apple Maps Bridge — Release Report (v1.0.0)

**Date:** 2026-12-08  
**GitHub Repository:** https://github.com/Abhirup-Sahoo/Apple-Maps-Bridge  
**Branch:** `main`  
**Latest Verified CI Commit SHA:** `4e1f55327ce2fbfc17581db06946d974e6b68d9f` (`4e1f553`)  
**Android Package ID (Release):** `com.abhirup.applemapsbridge`  
**Android Package ID (Debug):** `com.abhirup.applemapsbridge.debug`  
**Version:** `1.0.0` (`versionCode = 1`)

---

## Deliverable Status Matrix

| Deliverable | Status | Notes |
|---|---|---|
| Android source | **IMPLEMENTED AND VERIFIED** | Complete Kotlin + Jetpack Compose + Room + DataStore + OkHttp + MapKit JS WebView host. |
| Web source | **IMPLEMENTED AND VERIFIED** | Complete Vite + React + TypeScript app in `web/` with Vercel config (`web/vercel.json`). |
| Debug APK | **IMPLEMENTED AND VERIFIED** | Built locally (`release/android/Apple-Maps-Bridge-v1.0.0-debug.apk`), verified with `aapt2`/`apksigner`, installed & launched on `emulator-5554`. |
| Release APK | **IMPLEMENTED BUT NOT VERIFIED** | Built locally with R8 (`release/android/Apple-Maps-Bridge-v1.0.0-release.apk`) and in CI; **unsigned** because no release keystore was provided. |
| AAB | **IMPLEMENTED BUT NOT VERIFIED** | Built locally (`release/android/Apple-Maps-Bridge-v1.0.0-release.aab`) and in CI; **unsigned** because no release keystore was provided. |
| APK signing | **BLOCKED BY CREDENTIALS** | Debug APK is debug-signed (`CN=Android Debug`). Release signing requires keystore credentials (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`). |
| Unit tests | **IMPLEMENTED AND VERIFIED** | `:app:testDebugUnitTest` passed locally and in GitHub Actions (includes `AppleMapsUrlParserTest` and `ShortLinkResolverSecurityTest`). |
| Android UI tests | **IMPLEMENTED AND VERIFIED** | `ExampleRobolectricTest` Compose UI + intent + WebView allowlist tests passed in `:app:testDebugUnitTest`; `ACTION_VIEW`/`ACTION_SEND` verified on `emulator-5554`. |
| Web tests | **IMPLEMENTED AND VERIFIED** | `npm run lint` (`tsc --noEmit`), `npm test` (9/9 Vitest tests), and `npm run build` (`vite build`) passed locally and in GitHub Actions. |
| GitHub synchronization | **IMPLEMENTED AND VERIFIED** | All changes committed and pushed to `origin/main` (`Abhirup-Sahoo/Apple-Maps-Bridge`). |
| GitHub Actions | **IMPLEMENTED AND VERIFIED** | `Android Build & Test` and `Web Build & Test` both completed with `success` on `4e1f553`, uploading `android-build-artifacts` and `web-dist`. |
| GitHub Release | **BLOCKED BY CREDENTIALS** | `.github/workflows/release.yml` is implemented and ready for `v*` tags, but requires repository signing secrets (`ANDROID_KEYSTORE_*`) before publishing a signed production release. |

---

## Build Artifacts & SHA-256 Checksums

Local build outputs staged in `release/android/` (gitignored; not committed to Git history):

| Artifact | Size (bytes) | Signing Status | SHA-256 |
|---|---|---|---|
| `release/android/Apple-Maps-Bridge-v1.0.0-debug.apk` | 18,122,413 | Debug-signed (`CN=Android Debug`, SHA-256 `f67f2c668b6f54ac19ad0f0b1879e21cf4e69c82360acc8e072f5735b04d43c6`) | `91514E1208D0C3D76F4131B2E1A2B379522642D4C43E36DC177D210B5191647E` |
| `release/android/Apple-Maps-Bridge-v1.0.0-release.apk` | 1,692,548 | **UNSIGNED** (`Missing META-INF/MANIFEST.MF`) | `0BFB5281A4C5762A4B49C0C522071519A0A73A1D656B59D8CDD707BC9224B639` |
| `release/android/Apple-Maps-Bridge-v1.0.0-release.aab` | 3,867,651 | **UNSIGNED** | `E4AA5D7E4ACDD0ABAFC5567D4514771F35044419F7B282804B59A027ED360393` |

---

## GitHub Actions Workflow Runs

- **Android Build & Test (`android-build.yml`):** https://github.com/Abhirup-Sahoo/Apple-Maps-Bridge/actions/runs/48065938121 (`success`, uploaded `android-build-artifacts`)
- **Web Build & Test (`web-build.yml`):** https://github.com/Abhirup-Sahoo/Apple-Maps-Bridge/actions/runs/48065938188 (`success`, uploaded `web-dist`)
- **Release Pipeline (`release.yml`):** Configured for `v*` tags (requires signing secrets below).

---

## Signing & Credential Requirements

1. **Android Release Signing (for signed APK/AAB and `v1.0.0` GitHub Release):**
   - Configure the following GitHub Actions repository secrets:
     - `ANDROID_KEYSTORE_BASE64`
     - `ANDROID_KEYSTORE_PASSWORD`
     - `ANDROID_KEY_ALIAS`
     - `ANDROID_KEY_PASSWORD`
   - Once configured, push a version tag:
     ```bash
     git tag v1.0.0
     git push origin v1.0.0
     ```
2. **Optional Apple MapKit JS Preview (`APPLE_MAPS_TOKEN` / `VITE_APPLE_MAPS_TOKEN`):**
   - Currently unset (`AWAITING_APPLE_DEVELOPER_TOKEN`). Both Android and Web apps fall back cleanly to external navigation handoff (`geo:`, Google Maps, OpenStreetMap, Apple Maps Web).

---

## Exact Local Build Commands

### Android
```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease :app:bundleRelease
```

### Web
```powershell
cd web
npm ci
npm run lint
npm test
npm run build
```
