# Testing & Verification — Apple Maps Bridge

## Automated JVM & Robolectric Test Suites
Run all unit, security, and Compose UI tests locally without an emulator:
```bash
gradle :app:testDebugUnitTest
```

### Coverage Summary
- **`AppleMapsUrlParserTest`**: Place, Coordinate, Search, Directions (`source`/`destination` and `saddr`/`daddr`), Frame, Short Link, out-of-range coordinates, malformed percent-encoding, spoofed domains, insecure/XSS schemes, shared chat text extraction, navigation handoff URI builders, and QR matrix verification.
- **`ShortLinkResolverSecurityTest`**: SSRF blocking across IPv4/IPv6 private, loopback, link-local, metadata, CGNAT, and mapped ranges; localhost blocking; allowlisted redirect resolution; malicious external redirect rejection; 5-hop redirect cap.
- **`ExampleRobolectricTest`**: App launch, Compose URL input -> Destination Preview -> QR bottom sheet -> Back navigation, inline invalid-URL error handling, `ACTION_VIEW` & `ACTION_SEND` intent payload extraction, Settings theme toggle, and MapKit WebView host allowlist verification.

## Build Commands
- Debug APK: `gradle :app:assembleDebug` -> `app/build/outputs/apk/debug/app-debug.apk`
- Signed Release APK/AAB: requires release keystore credentials (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) configured in the CI/build environment.
