# Apple Maps Bridge — Security Specification

## Threat Model & Verified Controls

### 1. URL & Scheme Validation (`AppleMapsUrlParser`)
- **HTTPS-Only**: Rejects `http://`, `javascript:`, `file:`, `data:`, `intent:`, and custom schemes.
- **Exact Host Allowlist**: Accepts only `maps.apple.com` and `maps.apple` (blocks lookalike subdomains such as `maps.apple.com.evil.example`, embedded credentials `user@maps.apple.com`, custom ports, and control characters).
- **Safe Decoding & Coordinate Bounds**: Handles malformed percent-encoding gracefully without crashes; validates latitude (`-90..90`) and longitude (`-180..180`) as finite IEEE-754 numbers.

### 2. SSRF-Hardened Short-Link Resolution (`ShortLinkResolver` & `NetworkSecurityValidator`)
- Disables automatic OkHttp redirects (`followRedirects(false)`, `followSslRedirects(false)`) and validates every hop manually.
- Enforces **HTTPS-only** and exact allowlist (`maps.apple`, `maps.apple.com`) on the initial request and every `Location` redirect target.
- Enforces a strict cap of **5 redirects**, **5s connect/read timeouts**, **10s total call timeout**, and **64 KB max response size**.
- Custom OkHttp `Dns` validates every resolved `InetAddress` before socket connection, blocking:
  - Loopback (`127.0.0.0/8`, `::1`)
  - Private RFC1918 (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`)
  - Link-local & cloud metadata (`169.254.0.0/16`, `fe80::/10`)
  - CGNAT (`100.64.0.0/10`), Multicast, Unspecified (`0.0.0.0`), IPv6 Unique Local (`fc00::/7`), and IPv4-mapped IPv6 private addresses (`::ffff:127.0.0.1`, etc.).

### 3. Sandboxed WebView Policy (`MapKitPreviewPanel` & `mapkit_preview.html`)
- **Zero `@JavascriptInterface`**: No native bridge object is exposed to WebView JavaScript.
- **Strict Content Security Policy**: Restricts scripts, styles, and connections exclusively to official `cdn.apple-mapkit.com` and `*.apple.com` endpoints.
- **Locked WebView Settings**: `allowFileAccess = false`, `allowContentAccess = false`, `domStorageEnabled = false`, `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`, `cacheMode = LOAD_NO_CACHE`.
- **Navigation Allowlist**: `shouldOverrideUrlLoading` blocks all external navigations outside `bridge.local` and `*.apple-mapkit.com`.
- **JSON Escaping**: Destination coordinates and labels are serialized using `org.json.JSONObject` before invocation.

### 4. Secrets, Permissions & Manifest Hardening
- `android:usesCleartextTraffic="false"` enforced globally in `AndroidManifest.xml`.
- Zero dangerous runtime permissions requested (no GPS, storage, or background location permissions).
- `android:autoVerify="true"` is intentionally **not** declared on Apple's domains.
- Optional `APPLE_MAPS_TOKEN` is injected via Gradle Secrets / `BuildConfig` and never hardcoded or logged. Apple private signing keys (`.p8`) must never be bundled in the client APK.
