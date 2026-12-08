# Apple Maps Bridge — Architecture

## Overview
Apple Maps Bridge is a native Android interoperability application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, **DataStore Preferences**, **OkHttp**, and a strictly sandboxed **Android WebView** for optional, lazy-loaded **Apple MapKit JS** previews.

It inspects shared HTTPS Apple Maps links, normalizes location metadata without fabricating missing information, generates scannable offline QR codes, persists local recent/saved links without requiring a backend account, and hands off destinations cleanly to installed Android navigation apps or web fallbacks.

## Module Structure
```
app/src/main/
├── assets/
│   └── mapkit_preview.html            # CSP-hardened Apple MapKit JS preview host
├── java/com/example/
│   ├── MainActivity.kt                # Edge-to-edge host + ACTION_VIEW / ACTION_SEND dispatcher
│   ├── engine/
│   │   ├── AppleMapsModels.kt         # Normalized AppleMapsParseResult, GeoCoordinates, error codes
│   │   ├── AppleMapsUrlParser.kt      # Pure-JVM HTTPS URL detector, validator, decoder & normalizer
│   │   ├── ShortLinkResolver.kt       # SSRF-hardened OkHttp short-link resolver (max 5 hops)
│   │   ├── QrCodeGenerator.kt         # Pure Kotlin ISO/IEC 18004 QR encoder (offline, Level M)
│   │   └── NavigationHandoff.kt       # Safe geo:, Google Maps, OSM, Apple Web, Clipboard & Share Sheet
│   ├── data/
│   │   ├── BridgeLinkEntity.kt        # Room entity for recent links & saved bookmarks
│   │   ├── BridgeLinkDao.kt           # Reactive Flow DAO
│   │   ├── BridgeDatabase.kt          # Local SQLite database (no cloud dependency)
│   │   ├── BridgeRepository.kt        # Repository abstraction
│   │   └── PreferencesRepository.kt   # DataStore Preferences (theme, handoff default, history toggle)
│   └── ui/
│       ├── BridgeViewModel.kt         # MVVM StateFlow coordinator
│       ├── BridgeApp.kt               # Adaptive NavigationBar / NavigationRail + NavHost
│       ├── components/
│       │   ├── LinkListItem.kt        # Minimal link card row
│       │   ├── MapKitPreviewPanel.kt  # Lazy-loaded sandboxed WebView + awaiting-credentials fallback
│       │   └── QrCodeSheet.kt         # Material 3 ModalBottomSheet with QR bitmap
│       ├── screens/
│       │   ├── HomeScreen.kt          # URL input, Paste, Inspect, Recent Links, Supported Formats
│       │   ├── DestinationScreen.kt   # Full metadata inspection, MapKit preview, Handoff, Copy/Share/QR
│       │   ├── SavedScreen.kt         # Searchable local bookmarks
│       │   ├── SettingsScreen.kt      # Theme, default handoff app, privacy controls, MapKit status
│       │   └── LegalInfoScreen.kt     # About, Privacy Policy, Terms of Use
│       └── theme/
│           ├── Color.kt               # Warm-neutral light & dark charcoal tokens, precision blue accent
│           ├── Type.kt                # Bundled Inter & JetBrains Mono fonts
│           └── Theme.kt               # AppleMapsBridgeTheme
```

## Adaptive & Offline-First Design
- Uses `BoxWithConstraints` to switch between bottom `NavigationBar` (`< 600.dp`) and side `NavigationRail` (`>= 600.dp`) while capping content width at `640.dp` for tablet/foldable legibility.
- URL parsing, recent/saved lookup, clipboard copy, QR code generation, and `geo:` handoff operate completely offline.
- Only `maps.apple` short-link resolution and optional MapKit JS preview require network connectivity, and both degrade gracefully when offline.
