# HexTor

Unfiltered Android Tor browser powered by an embedded Tor daemon, a native C++17 SOCKS5 relay, fingerprint spoofing, and live leak auditing.

## Features

- Embedded Tor 0.4.9 routing with strict SOCKS5 remote DNS (zero direct fallback leaks)
- Native C++17 loopback relay and ChaCha20 514-byte cell inspection
- Default-on device, screen, WebGL, Audio, WebRTC, and timezone spoofing studio
- Live Website Footprint & Leak Audit screen
- Chrome-style Web Inspector (Console, DOM, Network, Storage, Spoof & Picker)
- Built-in page & text translation, vault bookmarks, burner temp mail, and ghost mode

## Build & Releases

- **Debug APK (CI automatic):** Runs on pushes and pull requests to build `HexTor-debug.apk`.
- **Final Release APK & Play Store AAB (on demand):**
  1. Open **Actions -> HexTor Android Build & Release -> Run workflow**.
  2. Keep `build_type = release` (or push a version tag such as `v1.0.0`).
  3. Download the signed `HexTor-*-release.apk` and `HexTor-*-playstore.aab` directly from the repository **Releases** page.

### Play Store Upload Signing Secrets

Before uploading `.aab` updates to Google Play Console, add these Repository Secrets in **Settings -> Secrets and variables -> Actions**:

- `KEYSTORE_BASE64`: Base64-encoded `.jks` upload keystore (with key alias `upload`)
- `STORE_PASSWORD`: Keystore password
- `KEY_PASSWORD`: Key password

### Local Gradle Commands

```bash
gradle :app:testDebugUnitTest -PforceNativeBuild=true
gradle :app:assembleDebug -PforceNativeBuild=true
gradle :app:bundleRelease -PforceNativeBuild=true
```
