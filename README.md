# HexTor

Unfiltered Android Tor browser powered by an embedded Tor daemon, a native C++17 SOCKS5 relay, fingerprint spoofing, and live leak auditing.

## Screenshots

<table>
  <tr>
    <td align="center"><b>Home &amp; Speed Dial</b></td>
    <td align="center"><b>Website Footprint Audit</b></td>
    <td align="center"><b>Spoofing Studio</b></td>
  </tr>
  <tr>
    <td><img src="public/assets/aistudio/Screenshot_20261205-144014_e78eeae2.jpg" alt="HexTor Home Screen" width="250"/></td>
    <td><img src="public/assets/Screenshot_20261205-144147_96eed8ce.jpg" alt="Website Footprint Audit" width="250"/></td>
    <td><img src="public/assets/Screenshot_20261205-144125_a31ee27d.jpg" alt="Spoofing Studio Device Presets" width="250"/></td>
  </tr>
  <tr>
    <td align="center"><b>Tor 0.4.9 &amp; Routing</b></td>
    <td align="center"><b>Privacy &amp; Behavior</b></td>
    <td align="center"><b>Circuit &amp; Relay Inspector</b></td>
  </tr>
  <tr>
    <td><img src="public/assets/Screenshot_20261205-144056_85481bf0.jpg" alt="Tor 0.4.9 and Routing Settings" width="250"/></td>
    <td><img src="public/assets/Screenshot_20261205-144107_bc6093f6.jpg" alt="Browser Privacy Settings" width="250"/></td>
    <td><img src="public/assets/Screenshot_20261205-144204_44d318fe.jpg" alt="Deep Circuit and Relay Inspector" width="250"/></td>
  </tr>
</table>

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
