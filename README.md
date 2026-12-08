# Apple Maps Bridge

**Apple Maps Bridge** is an open, privacy-first interoperability utility for **Android** and **Web** that inspects shared HTTPS Apple Maps links (`maps.apple.com` and `maps.apple`), extracts location metadata without fabricating missing fields, and hands off destinations cleanly to native navigation apps or web maps.

---

## Features

- **Strict URL Intelligence Engine:** Detects, validates, and normalizes `/place`, `/search`, `/directions`, `/frame`, coordinate (`ll`, `coordinate`, `center`, `sll`), and `maps.apple` short links.
- **SSRF-Hardened Short-Link Resolution (Android):** Resolves `maps.apple` redirects over HTTPS only with strict host allowlisting, DNS validation blocking loopback/private/link-local/CGNAT/ULA ranges, a 5-hop cap, and bounded timeouts/response sizes.
- **Native Android Integration:** Handles `ACTION_VIEW` (`https://maps.apple.com`, `https://maps.apple`) and `ACTION_SEND` (`text/plain`) intents, extracts links from shared messages, and launches `geo:`, Google Maps, OpenStreetMap, or Apple Maps Web.
- **Offline QR Codes & Local History:** Pure-Kotlin ISO/IEC 18004 QR code generator, offline Room + DataStore persistence on Android, and `localStorage` recent/saved locations on Web.
- **Optional MapKit JS Preview:** Sandboxed, lazy-loaded WebView preview on Android (zero `@JavascriptInterface`, strict CSP) when `APPLE_MAPS_TOKEN` is configured; cleanly falls back to *Awaiting Credentials* and external handoff when unset.
- **Responsive Light & Dark UI:** Adaptive Jetpack Compose (`NavigationBar` / `NavigationRail`) on Android and responsive Vite + React + TypeScript (`color-scheme: light dark`) on Web.

---

## Repository Structure

```text
├── app/                        # Native Android app (Kotlin, Jetpack Compose, Room, OkHttp)
├── web/                        # Responsive Web app (Vite, React, TypeScript, Vitest)
├── docs/                       # Architecture, Security, Privacy, Terms, API, Testing & Release docs
├── release/android/            # Release artifact staging guide (binaries excluded from Git)
├── .github/workflows/          # CI/CD pipelines (android-build.yml, web-build.yml, release.yml)
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew / gradlew.bat
```

---

## Quick Start

### Android (`com.abhirup.applemapsbridge`)

Requirements: JDK 17 and Android SDK (compileSdk `36`, minSdk `26`).

```powershell
# Run unit, SSRF security, and Robolectric Compose UI tests
.\gradlew.bat :app:testDebugUnitTest

# Run Android Lint
.\gradlew.bat :app:lintDebug

# Build Debug APK
.\gradlew.bat :app:assembleDebug

# Build Release APK & AAB (requires signing env vars when -PrequireReleaseSigning=true is set)
.\gradlew.bat :app:assembleRelease :app:bundleRelease
```

On Linux/macOS, use `./gradlew` instead of `.\gradlew.bat`.

### Web (`web/`)

Requirements: Node.js 22+ and npm.

```bash
cd web
npm ci
npm run lint
npm test
npm run build
```

See [docs/WEB_DEPLOYMENT.md](docs/WEB_DEPLOYMENT.md) for Vercel deployment instructions and optional `VITE_APPLE_MAPS_TOKEN` configuration.

---

## Release Signing & GitHub Releases

- Local build outputs are staged in `release/android/` and excluded from Git history via `.gitignore`.
- Automated releases in [`.github/workflows/release.yml`](.github/workflows/release.yml) trigger on `v*` tags (e.g., `v1.0.0`), run Web + Android checks, build signed release APK/AAB artifacts using GitHub Actions Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`), verify both `apksigner` and `jarsigner` signatures, generate `SHA256SUMS.txt`, and publish the GitHub Release.
- See [release/android/README.md](release/android/README.md) for local and CI signing setup.

---

## Documentation

| Document | Description |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Android module structure & offline-first design |
| [docs/SECURITY.md](docs/SECURITY.md) | URL allowlisting, SSRF protection & WebView sandboxing |
| [docs/API.md](docs/API.md) | Normalized data model & Apple MapKit JS compliance |
| [docs/TESTING.md](docs/TESTING.md) | Automated unit, security & Robolectric UI test coverage |
| [docs/WEB_DEPLOYMENT.md](docs/WEB_DEPLOYMENT.md) | Web build & Vercel deployment guide |
| [docs/PRIVACY.md](docs/PRIVACY.md) | Local-first privacy policy |
| [docs/TERMS.md](docs/TERMS.md) | Terms of use & trademark notice |
| [docs/PROJECT_AUDIT.md](docs/PROJECT_AUDIT.md) | Initial repository audit |
| [docs/RELEASE_REPORT.md](docs/RELEASE_REPORT.md) | Current v1.0.0 build, CI & signing status |
