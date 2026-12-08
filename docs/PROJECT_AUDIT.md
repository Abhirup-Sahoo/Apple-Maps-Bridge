# Apple Maps Bridge — Project Audit

**Audit Date:** 2026-12-08  
**Repository:** https://github.com/Abhirup-Sahoo/Apple-Maps-Bridge  
**Branch:** `main` (HEAD at `9b6510b` before audit)  
**Product:** Apple Maps Bridge v1.0.0 (Android + Web)

---

## 1. Existing Repository Inventory

### Git & Tooling State
- **Remote:** `origin` -> `https://github.com/Abhirup-Sahoo/Apple-Maps-Bridge.git`
- **Branch:** `main` (3 prior commits: `18282f3`, `7e8e986`, `9b6510b`)
- **Working tree at audit start:** Clean
- **Local environment:**
  - Java: OpenJDK 17.0.21.1
  - Node.js: v26.14.0, npm: 12.2.2
  - Android SDK: Installed at `%LOCALAPPDATA%\Android\Sdk` (platforms `android-34`, `android-36`, `android-37`; build-tools `34.0.0`, `36.0.0`)
  - GitHub CLI (`gh`): v2.106.1 (authenticated)

### Existing Android Source Files
- `gradlew` and `gradle/wrapper/gradle-wrapper.jar`
- `app/src/main/java/com/example/MainActivity.kt` (`ACTION_VIEW` and `ACTION_SEND` intent dispatcher)
- `app/src/main/java/com/example/engine/AppleMapsUrlParser.kt` (HTTPS-only parser, coordinate validation, URL extraction)
- `app/src/main/java/com/example/engine/ShortLinkResolver.kt` (SSRF-hardened OkHttp short-link resolver, max 5 hops)
- `app/src/main/java/com/example/ui/BridgeApp.kt` (Adaptive `NavigationBar` / `NavigationRail` + `NavHost`)
- `app/src/main/java/com/example/ui/components/LinkListItem.kt`
- `app/src/main/java/com/example/ui/components/QrCodeSheet.kt`
- `app/src/main/java/com/example/ui/screens/HomeScreen.kt`
- `app/src/main/java/com/example/ui/screens/DestinationScreen.kt`
- `app/src/main/java/com/example/ui/screens/SavedScreen.kt`
- `app/src/main/java/com/example/ui/screens/SettingsScreen.kt`
- `app/src/main/java/com/example/ui/screens/LegalInfoScreen.kt`
- `app/src/test/java/com/example/AppleMapsUrlParserTest.kt`
- `app/src/test/java/com/example/ShortLinkResolverSecurityTest.kt`
- `app/src/test/java/com/example/ExampleRobolectricTest.kt`

### Existing Documentation
- `docs/API.md`
- `docs/ARCHITECTURE.md`
- `docs/PRIVACY.md`
- `docs/SECURITY.md`
- `docs/TERMS.md`
- `docs/TESTING.md`

### Existing Web Application
- **None.** No `web/` directory, `package.json`, or web build configuration exists in the repository.

### Existing CI/CD & Repository Config
- **None.** No `.gitignore`, `.github/workflows/`, or `release/` directory exists.

---

## 2. Missing Files & Implementation Blockers

1. **Missing Gradle Configuration & Wrapper Metadata:**
   - Missing `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle.properties`, `gradlew.bat`, and `gradle/wrapper/gradle-wrapper.properties`.
   - **Impact:** Cannot compile or run `:app:testDebugUnitTest` or `:app:assembleDebug` until created.
2. **Missing Android Manifest, Resources & Assets:**
   - Missing `app/src/main/AndroidManifest.xml`, `res/values/strings.xml`, `res/values/themes.xml`, launcher icons (`mipmap-*`), `R.drawable.ic_bridge_logo_fg_1796575163286`, and `app/src/main/assets/mapkit_preview.html`.
3. **Missing Android Engine, Data, ViewModel & Theme Classes:**
   - Referenced by existing UI/tests but absent from the repo:
     - `engine/AppleMapsModels.kt`
     - `engine/QrCodeGenerator.kt`
     - `engine/NavigationHandoff.kt`
     - `data/BridgeLinkEntity.kt`, `BridgeLinkDao.kt`, `BridgeDatabase.kt`, `BridgeRepository.kt`, `PreferencesRepository.kt`
     - `ui/BridgeViewModel.kt`
     - `ui/components/MapKitPreviewPanel.kt`
     - `ui/theme/Color.kt`, `Type.kt`, `Theme.kt`
4. **Missing Web Application:**
   - No responsive web application or Vercel deployment configuration exists.
5. **Missing CI/CD & Release Automation:**
   - No `.github/workflows/android-build.yml`, `web-build.yml`, or `release.yml`.
6. **Credential Blockers (External):**
   - **Apple MapKit JS Token (`APPLE_MAPS_TOKEN`):** Not present in environment. MapKit JS preview must gracefully display an "Awaiting Credentials" fallback and route users to external navigation handoff without fabricating map functionality.
   - **Android Release Signing Keystore:** Not present in environment. Local release APK/AAB builds will be unsigned unless signing credentials are provided; GitHub Actions release workflow will use `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` secrets when configured.

---

## 3. Package Identifier Note
- Existing Android source files use `package com.example` (e.g., `com.example.MainActivity`, `com.example.engine.*`, `com.example.ui.*`).
- `applicationId` in `app/build.gradle.kts` will be set to `com.abhirup.applemapsbridge` (as requested for the release identity) while keeping `namespace = "com.example"` so all existing `com.example.R` imports and tests remain intact without breaking working code.
