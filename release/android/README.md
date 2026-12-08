# Apple Maps Bridge — Android Release Artifacts

Generated Android build outputs are placed in this directory locally and are **not** committed to Git history (`.apk` and `.aab` files are ignored by `.gitignore`).

## Expected Filenames
- `Apple-Maps-Bridge-v1.0.0-debug.apk`
- `Apple-Maps-Bridge-v1.0.0-release.apk`
- `Apple-Maps-Bridge-v1.0.0-release.aab`

## Official Distribution Channels
1. **GitHub Releases** (automated on `v*` tags via `.github/workflows/release.yml`)
2. **GitHub Actions Workflow Artifacts** (on `main` pushes and PRs via `.github/workflows/android-build.yml`)

## Configuring Release Signing
To produce a signed release APK and AAB locally, export:
- `ANDROID_KEYSTORE_PATH` (path to `.jks` / `.keystore`)
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

In GitHub Actions, configure repository secrets:
- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

When signing credentials are not configured, `:app:assembleRelease` and `:app:bundleRelease` produce **unsigned** release artifacts and must not be labeled as signed production releases.
