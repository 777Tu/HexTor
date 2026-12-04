# HexTor

An Android Tor browser built with Kotlin, Jetpack Compose, and a native C++ relay. Maintained by **bnd (BignatureDev)**.

## Features

- Embedded Tor routing and SOCKS5 relay
- Onion and clearnet browsing
- Privacy and fingerprint controls
- Browser tabs, bookmarks, and history
- Built-in web inspector and page translation

## Build

```bash
gradle :app:testDebugUnitTest -PforceNativeBuild=true
gradle :app:assembleDebug -PforceNativeBuild=true
```
