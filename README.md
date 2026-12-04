# HexTor

Unfiltered Android `.onion` v3 & clearnet privacy browser built with **Kotlin / Jetpack Compose** and a **C++17 native SOCKS5/HTTP relay** paired with an **embedded Tor 0.4.9 daemon**.

**Package ID:** `com.bnd.hextor.v7k9mx`  
**Author:** bnd (BigNatureDev)

---

## Key Capabilities

- **Zero-Filter Routing:** Direct access to `.onion` v3 hidden services, custom ports, raw IPv4/IPv6 targets, and clearnet URLs with SafeBrowsing disabled and remote DNS resolution (`ATYP 0x03`) inside Tor.
- **Built-in Tor 0.4.9 + C++17 Relay:** Embedded Tor daemon bootstraps automatically and chains behind a fail-closed local C++17 POSIX socket relay (no Orbot required; external SOCKS5 optional).
- **Anti-Fingerprint Spoofing Studio:** Prebuilt desktop, phone, and tablet profiles (`Tor Linux x86_64`, `Windows 11`, `macOS`, `Pixel 9 Pro`, `Galaxy S24 Ultra`, `iPhone 16 Pro Max`, etc.), plus a manual device/screen editor and dedicated `Time & Locale` / `GPU & Hash` / `Headers & Sensors` tabs.
- **Website Footprint Audit (Shield Button):** Live WebView probe showing what websites currently detect (`User-Agent`, `Client Hints`, `Date().toString()`, `Intl TimeZone`, `WebGL`, `WebRTC / MediaDevices`, `X-Requested-With`) and flagging potential leaks.
- **Chrome-Style Web Inspector:** Offline DevTools overlay (`Elements` DOM tree + picker + computed styles, `Console` REPL, `Network` entries, `Resources` storage/cookies, `Sources`, `Info`, `Snippets`).
- **Vault, Temp Mail & Translator:** Built-in `.onion` & clearnet bookmarks (including **Toracle** `.onion` search and **Temp Gmail**), ephemeral Ghost tabs, and on-demand page/text translation routed through Tor.

---

## How to Use

1. **Wait for Tor Live:** On the start screen, check the top-right status badge (`TOR BOOT %` -> `TOR 0.4.9 :port LIVE`). All traffic pauses until Tor and the local relay are bound.
2. **Browse or Search:** Enter any `.onion` v3 URL, IP address, or search query in the omnibox (`>_`) or tap any Vault shortcut.
3. **Check Footprint & Spoofing:**
   - Tap the **Shield** icon in the bottom bar to run a live leak check and inspect what sites see.
   - Tap **Configure Spoofing** to switch device presets, type custom phone dimensions/UA, change timezone/locale, or tweak WebGL/sensor shields.
4. **Inspect or Translate:** Open the `⋮` menu for **Web Inspector**, **Translate Page / Text**, **Find in Page**, and **Zoom** controls.
5. **Burn Identity:** Tap the **Flame** icon in the bottom bar to wipe cookies, cache, storage, and request a fresh Tor circuit (`NEWNYM`).
6. **Settings:** Tap the **Gear** icon to switch Tor/Direct routing, choose external SOCKS5, select default search engine, or toggle Ghost mode and JS.

---

## Build APK

### GitHub Actions (Automatic)
Push to `main` or trigger **Build HexTor Android APK** in the **Actions** tab, then download `HexTor-APK` from workflow artifacts.

### Local Build
```bash
gradle :app:testDebugUnitTest -PforceNativeBuild=true
gradle :app:assembleDebug -PforceNativeBuild=true
```
