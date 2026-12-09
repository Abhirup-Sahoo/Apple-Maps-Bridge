# Apple Maps Bridge

**Apple Maps Bridge** is an open, privacy-first interoperability utility for **Android** and **Web** that inspects shared HTTPS Apple Maps links, extracts destination metadata without fabricating missing details, and hands off locations cleanly to native navigation apps or web maps.

---

## Key Features

- **URL Intelligence Engine:** Detects, validates, and normalizes `/place`, `/search`, `/directions`, `/frame`, coordinate (`ll`, `coordinate`, `center`, `sll`), and `maps.apple` short links.
- **SSRF-Hardened Short-Link Resolution:** Resolves `maps.apple` redirects over HTTPS only with strict host allowlisting, DNS IP validation, bounded redirect hops, and strict timeouts.
- **Native Android Integration:** Supports `ACTION_VIEW` (`https://maps.apple.com`, `https://maps.apple`) and `ACTION_SEND` (`text/plain`) intents, clipboard extraction, and external handoff to `geo:`, Google Maps, OpenStreetMap, or Apple Maps Web.
- **Offline QR Codes & Local History:** Includes a pure-Kotlin ISO/IEC 18004 QR code encoder, local Room + DataStore persistence on Android, and `localStorage` bookmarks on Web.
- **Responsive Light & Dark UI:** Adaptive Jetpack Compose UI on Android and responsive React UI on Web with automatic system, light, and dark theme support.

---

## Supported Platforms

- **Android** (API 26+)
- **Web** (Modern desktop & mobile browsers)

---

## Technology Stack

- **Android:** Kotlin, Jetpack Compose (Material 3), Room, DataStore Preferences, OkHttp, Robolectric
- **Web:** TypeScript, React, Vite, Vitest

---

## Repository Structure

```text
Apple-Maps-Bridge/
├── app/                   # Native Android application source & tests
├── web/                   # Responsive Web application source & tests
├── docs/                  # Architecture, security, privacy, and compliance notes
├── .github/workflows/     # Automated CI workflows
└── .gitignore
```
