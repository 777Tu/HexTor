# HexTor

Unfiltered Android Tor browser powered by an embedded Tor daemon, a native C++17 SOCKS5 relay, fingerprint spoofing, and live leak auditing.

## Features

- Embedded Tor 0.4.9 routing with strict SOCKS5 remote DNS (zero direct fallback leaks)
- Native C++17 loopback relay and ChaCha20 514-byte cell inspection
- Default-on device, screen, WebGL, Audio, WebRTC, and timezone spoofing studio
- Live Website Footprint & Leak Audit screen
- Chrome-style Web Inspector (Console, DOM, Network, Storage, Spoof & Picker)
- Built-in page & text translation, vault bookmarks, burner temp mail, and ghost mode


### Local Gradle Commands

```bash
gradle :app:testDebugUnitTest -PforceNativeBuild=true
gradle :app:assembleDebug -PforceNativeBuild=true
gradle :app:bundleRelease -PforceNativeBuild=true
```
