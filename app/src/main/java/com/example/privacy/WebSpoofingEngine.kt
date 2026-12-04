package com.example.privacy

enum class SpoofProfile(
    val label: String,
    val category: String,
    val description: String,
    val userAgent: String,
    val platform: String,
    val oscpu: String,
    val vendor: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val pixelRatio: Float,
    val hardwareConcurrency: Int,
    val deviceMemory: Int,
    val touchPoints: Int,
    val isMobile: Boolean,
    val chPlatform: String,
    val webGlVendor: String,
    val webGlRenderer: String,
) {
    TOR_LINUX_DESKTOP(
        label = "Tor Browser Linux x86_64",
        category = "Desktop",
        description = "1366x768 • DPR 1.0 • 4 cores • 8GB • Firefox 128 ESR",
        userAgent = "Mozilla/5.0 (X11; Linux x86_64; rv:128.0) Gecko/20100101 Firefox/128.0",
        platform = "Linux x86_64",
        oscpu = "Linux x86_64",
        vendor = "",
        screenWidth = 1366,
        screenHeight = 768,
        pixelRatio = 1.0f,
        hardwareConcurrency = 4,
        deviceMemory = 8,
        touchPoints = 0,
        isMobile = false,
        chPlatform = "Linux",
        webGlVendor = "Mesa",
        webGlRenderer = "ANGLE (Mesa, llvmpipe, OpenGL 4.5)",
    ),
    WINDOWS_GENERIC(
        label = "Windows 11 Firefox ESR",
        category = "Desktop",
        description = "1920x1080 • DPR 1.0 • 8 cores • 8GB • Win64",
        userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0",
        platform = "Win32",
        oscpu = "Windows NT 10.0; Win64; x64",
        vendor = "",
        screenWidth = 1920,
        screenHeight = 1080,
        pixelRatio = 1.0f,
        hardwareConcurrency = 8,
        deviceMemory = 8,
        touchPoints = 0,
        isMobile = false,
        chPlatform = "Windows",
        webGlVendor = "Google Inc. (Microsoft)",
        webGlRenderer = "ANGLE (Microsoft, Microsoft Basic Render Driver Direct3D11 vs_5_0 ps_5_0)",
    ),
    MACOS_GENERIC(
        label = "macOS Sequoia Firefox ESR",
        category = "Desktop",
        description = "1440x900 • DPR 2.0 • 8 cores • 16GB • MacIntel",
        userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10.15; rv:128.0) Gecko/20100101 Firefox/128.0",
        platform = "MacIntel",
        oscpu = "Intel Mac OS X 10.15",
        vendor = "",
        screenWidth = 1440,
        screenHeight = 900,
        pixelRatio = 2.0f,
        hardwareConcurrency = 8,
        deviceMemory = 16,
        touchPoints = 0,
        isMobile = false,
        chPlatform = "macOS",
        webGlVendor = "Apple Inc.",
        webGlRenderer = "Apple GPU",
    ),
    PIXEL_9_PRO(
        label = "Google Pixel 9 Pro",
        category = "Phone",
        description = "412x915 • DPR 3.0 • 8 cores • 12GB • Android 15",
        userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        platform = "Linux armv8l",
        oscpu = "",
        vendor = "Google Inc.",
        screenWidth = 412,
        screenHeight = 915,
        pixelRatio = 3.0f,
        hardwareConcurrency = 8,
        deviceMemory = 12,
        touchPoints = 5,
        isMobile = true,
        chPlatform = "Android",
        webGlVendor = "Google Inc. (ARM)",
        webGlRenderer = "ANGLE (ARM, Mali-G715, OpenGL ES 3.2)",
    ),
    SAMSUNG_S24_ULTRA(
        label = "Samsung Galaxy S24 Ultra",
        category = "Phone",
        description = "412x915 • DPR 3.5 • 8 cores • 12GB • Android 14",
        userAgent = "Mozilla/5.0 (Linux; Android 14; SM-S928B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        platform = "Linux armv8l",
        oscpu = "",
        vendor = "Google Inc.",
        screenWidth = 412,
        screenHeight = 915,
        pixelRatio = 3.5f,
        hardwareConcurrency = 8,
        deviceMemory = 12,
        touchPoints = 5,
        isMobile = true,
        chPlatform = "Android",
        webGlVendor = "Qualcomm",
        webGlRenderer = "Adreno (TM) 750",
    ),
    IPHONE_16_PRO_MAX(
        label = "iPhone 16 Pro Max",
        category = "Phone",
        description = "430x932 • DPR 3.0 • 6 cores • 8GB • iOS 18.1",
        userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1",
        platform = "iPhone",
        oscpu = "",
        vendor = "Apple Computer, Inc.",
        screenWidth = 430,
        screenHeight = 932,
        pixelRatio = 3.0f,
        hardwareConcurrency = 6,
        deviceMemory = 8,
        touchPoints = 5,
        isMobile = true,
        chPlatform = "iOS",
        webGlVendor = "Apple Inc.",
        webGlRenderer = "Apple GPU",
    ),
    IPHONE_14(
        label = "iPhone 14",
        category = "Phone",
        description = "390x844 • DPR 3.0 • 6 cores • 6GB • iOS 17.6",
        userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.6 Mobile/15E148 Safari/604.1",
        platform = "iPhone",
        oscpu = "",
        vendor = "Apple Computer, Inc.",
        screenWidth = 390,
        screenHeight = 844,
        pixelRatio = 3.0f,
        hardwareConcurrency = 6,
        deviceMemory = 6,
        touchPoints = 5,
        isMobile = true,
        chPlatform = "iOS",
        webGlVendor = "Apple Inc.",
        webGlRenderer = "Apple GPU",
    ),
    XIAOMI_14_PRO(
        label = "Xiaomi 14 Pro",
        category = "Phone",
        description = "393x873 • DPR 3.0 • 8 cores • 12GB • Android 14",
        userAgent = "Mozilla/5.0 (Linux; Android 14; 23116PN5BC) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36",
        platform = "Linux armv8l",
        oscpu = "",
        vendor = "Google Inc.",
        screenWidth = 393,
        screenHeight = 873,
        pixelRatio = 3.0f,
        hardwareConcurrency = 8,
        deviceMemory = 12,
        touchPoints = 5,
        isMobile = true,
        chPlatform = "Android",
        webGlVendor = "Qualcomm",
        webGlRenderer = "Adreno (TM) 750",
    ),
    ONEPLUS_12(
        label = "OnePlus 12",
        category = "Phone",
        description = "412x919 • DPR 3.5 • 8 cores • 16GB • Android 14",
        userAgent = "Mozilla/5.0 (Linux; Android 14; CPH2581) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36",
        platform = "Linux armv8l",
        oscpu = "",
        vendor = "Google Inc.",
        screenWidth = 412,
        screenHeight = 919,
        pixelRatio = 3.5f,
        hardwareConcurrency = 8,
        deviceMemory = 16,
        touchPoints = 5,
        isMobile = true,
        chPlatform = "Android",
        webGlVendor = "Qualcomm",
        webGlRenderer = "Adreno (TM) 750",
    ),
    IPAD_PRO_13(
        label = "iPad Pro 13-inch",
        category = "Tablet",
        description = "1024x1366 • DPR 2.0 • 8 cores • 8GB • iPadOS 18",
        userAgent = "Mozilla/5.0 (iPad; CPU OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1",
        platform = "iPad",
        oscpu = "",
        vendor = "Apple Computer, Inc.",
        screenWidth = 1024,
        screenHeight = 1366,
        pixelRatio = 2.0f,
        hardwareConcurrency = 8,
        deviceMemory = 8,
        touchPoints = 5,
        isMobile = false,
        chPlatform = "iOS",
        webGlVendor = "Apple Inc.",
        webGlRenderer = "Apple GPU",
    ),
    RANDOMIZED_SESSION(
        label = "Randomized Per-Session",
        category = "Dynamic",
        description = "Rotates device identity, viewport & hardware on every Burn/Session",
        userAgent = "Mozilla/5.0 (X11; Linux x86_64; rv:128.0) Gecko/20100101 Firefox/128.0",
        platform = "Linux x86_64",
        oscpu = "Linux x86_64",
        vendor = "",
        screenWidth = 1280,
        screenHeight = 720,
        pixelRatio = 1.0f,
        hardwareConcurrency = 4,
        deviceMemory = 4,
        touchPoints = 0,
        isMobile = false,
        chPlatform = "Linux",
        webGlVendor = "Mesa",
        webGlRenderer = "ANGLE (Mesa, llvmpipe, OpenGL 4.5)",
    ),
    CUSTOM_MANUAL(
        label = "Custom Manual Device",
        category = "Custom",
        description = "Use your own typed phone model, screen size, DPR, cores & UA",
        userAgent = "Mozilla/5.0 (Linux; Android 14; Pixel 8a) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        platform = "Linux armv8l",
        oscpu = "",
        vendor = "Google Inc.",
        screenWidth = 412,
        screenHeight = 915,
        pixelRatio = 2.625f,
        hardwareConcurrency = 8,
        deviceMemory = 8,
        touchPoints = 5,
        isMobile = true,
        chPlatform = "Android",
        webGlVendor = "Mesa",
        webGlRenderer = "ANGLE (Mesa, llvmpipe, OpenGL 4.5)",
    ),
}

enum class SpoofTimezonePreset(
    val zoneId: String,
    val label: String,
    val offsetMinutesWestOfUtc: Int,
    val gmtBadge: String,
    val fullName: String,
) {
    UTC("UTC", "UTC (Tor Standard)", 0, "GMT+0000", "Coordinated Universal Time"),
    NEW_YORK("America/New_York", "New York (EST)", 300, "GMT-0500", "Eastern Standard Time"),
    LOS_ANGELES("America/Los_Angeles", "Los Angeles (PST)", 480, "GMT-0800", "Pacific Standard Time"),
    LONDON("Europe/London", "London (GMT)", 0, "GMT+0000", "Greenwich Mean Time"),
    BERLIN("Europe/Berlin", "Berlin (CET)", -60, "GMT+0100", "Central European Standard Time"),
    AMSTERDAM("Europe/Amsterdam", "Amsterdam (CET)", -60, "GMT+0100", "Central European Standard Time"),
    TOKYO("Asia/Tokyo", "Tokyo (JST)", -540, "GMT+0900", "Japan Standard Time"),
    SINGAPORE("Asia/Singapore", "Singapore (SGT)", -480, "GMT+0800", "Singapore Standard Time"),
}

enum class SpoofLocalePreset(val tag: String, val label: String) {
    EN_US("en-US", "English (US)"),
    EN_GB("en-GB", "English (UK)"),
    DE_DE("de-DE", "German (DE)"),
    FR_FR("fr-FR", "French (FR)"),
    NL_NL("nl-NL", "Dutch (NL)"),
    JA_JP("ja-JP", "Japanese (JP)"),
}

data class SpoofConfig(
    val enabled: Boolean = true,
    val profile: SpoofProfile = SpoofProfile.TOR_LINUX_DESKTOP,
    // Custom manual device fields
    val customDeviceName: String = "Pixel 8a",
    val customUserAgent: String = "",
    val customPlatform: String = "Linux armv8l",
    val customScreenWidth: Int = 412,
    val customScreenHeight: Int = 915,
    val customPixelRatio: Float = 3.0f,
    val customHardwareConcurrency: Int = 8,
    val customDeviceMemory: Int = 8,
    val customMaxTouchPoints: Int = 5,
    // Custom GPU overrides
    val customWebGlVendor: String = "",
    val customWebGlRenderer: String = "",
    // Time & Locale section
    val spoofTimezoneUtc: Boolean = true,
    val timezoneId: String = "UTC",
    val localeTag: String = "en-US",
    // Fingerprint & Network flags
    val spoofCanvasAndAudio: Boolean = true,
    val spoofWebGl: Boolean = true,
    val blockWebRtc: Boolean = true,
    val spoofScreenMetrics: Boolean = true,
    val spoofHardwareStats: Boolean = true,
    val blockSensorsAndBattery: Boolean = true,
    val stripRequestedWithHeader: Boolean = true,
    val spoofClientHints: Boolean = true,
    val stripJsReferrer: Boolean = true,
)

data class ResolvedSpoofIdentity(
    val profile: SpoofProfile,
    val deviceLabel: String,
    val userAgent: String,
    val platform: String,
    val oscpu: String,
    val vendor: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val pixelRatio: Float,
    val hardwareConcurrency: Int,
    val deviceMemory: Int,
    val touchPoints: Int,
    val isMobile: Boolean,
    val chPlatform: String,
    val webGlVendor: String,
    val webGlRenderer: String,
    val timezoneId: String,
    val timezoneOffsetMinutes: Int,
    val timezoneGmtBadge: String,
    val timezoneFullName: String,
    val localeTag: String,
)

object WebSpoofingEngine {

    fun resolveEffectiveProfile(config: SpoofConfig, sessionEpoch: Long): SpoofProfile {
        if (config.profile != SpoofProfile.RANDOMIZED_SESSION) return config.profile
        val pool = listOf(
            SpoofProfile.TOR_LINUX_DESKTOP,
            SpoofProfile.WINDOWS_GENERIC,
            SpoofProfile.MACOS_GENERIC,
            SpoofProfile.PIXEL_9_PRO,
            SpoofProfile.IPHONE_16_PRO_MAX,
        )
        val idx = ((sessionEpoch.coerceAtLeast(1L) - 1L) % pool.size).toInt()
        return pool[idx]
    }

    fun resolveIdentity(config: SpoofConfig, sessionEpoch: Long = 1L): ResolvedSpoofIdentity {
        val prof = resolveEffectiveProfile(config, sessionEpoch)
        val tzPreset = SpoofTimezonePreset.entries.firstOrNull { it.zoneId.equals(config.timezoneId, ignoreCase = true) }
        val tzId = config.timezoneId.trim().ifBlank { "UTC" }
        val tzOffset = tzPreset?.offsetMinutesWestOfUtc ?: 0
        val tzGmt = tzPreset?.gmtBadge ?: "GMT+0000"
        val tzFull = tzPreset?.fullName ?: tzId
        val loc = config.localeTag.trim().ifBlank { "en-US" }

        val customGlV = config.customWebGlVendor.trim()
        val customGlR = config.customWebGlRenderer.trim()

        return if (prof == SpoofProfile.CUSTOM_MANUAL) {
            val cleanDevice = config.customDeviceName.trim().ifBlank { "Generic Phone" }
            val ua = config.customUserAgent.trim().ifBlank {
                "Mozilla/5.0 (Linux; Android 14; $cleanDevice) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            }
            val plat = config.customPlatform.trim().ifBlank { "Linux armv8l" }
            val isMob = ua.contains("Mobile", ignoreCase = true) || config.customMaxTouchPoints > 0
            val chPlat = when {
                ua.contains("iPhone", ignoreCase = true) || ua.contains("iPad", ignoreCase = true) -> "iOS"
                ua.contains("Windows", ignoreCase = true) -> "Windows"
                ua.contains("Macintosh", ignoreCase = true) -> "macOS"
                ua.contains("Android", ignoreCase = true) -> "Android"
                else -> "Linux"
            }
            ResolvedSpoofIdentity(
                profile = prof,
                deviceLabel = cleanDevice,
                userAgent = ua,
                platform = plat,
                oscpu = if (ua.contains("Firefox")) plat else "",
                vendor = if (ua.contains("Firefox")) "" else "Google Inc.",
                screenWidth = config.customScreenWidth.coerceIn(240, 4096),
                screenHeight = config.customScreenHeight.coerceIn(320, 4096),
                pixelRatio = config.customPixelRatio.coerceIn(1.0f, 4.0f),
                hardwareConcurrency = config.customHardwareConcurrency.coerceIn(1, 32),
                deviceMemory = config.customDeviceMemory.coerceIn(1, 64),
                touchPoints = config.customMaxTouchPoints.coerceIn(0, 10),
                isMobile = isMob,
                chPlatform = chPlat,
                webGlVendor = customGlV.ifBlank { prof.webGlVendor },
                webGlRenderer = customGlR.ifBlank { prof.webGlRenderer },
                timezoneId = tzId,
                timezoneOffsetMinutes = tzOffset,
                timezoneGmtBadge = tzGmt,
                timezoneFullName = tzFull,
                localeTag = loc,
            )
        } else {
            ResolvedSpoofIdentity(
                profile = prof,
                deviceLabel = prof.label,
                userAgent = prof.userAgent,
                platform = prof.platform,
                oscpu = prof.oscpu,
                vendor = prof.vendor,
                screenWidth = prof.screenWidth,
                screenHeight = prof.screenHeight,
                pixelRatio = prof.pixelRatio,
                hardwareConcurrency = prof.hardwareConcurrency,
                deviceMemory = prof.deviceMemory,
                touchPoints = prof.touchPoints,
                isMobile = prof.isMobile,
                chPlatform = prof.chPlatform,
                webGlVendor = customGlV.ifBlank { prof.webGlVendor },
                webGlRenderer = customGlR.ifBlank { prof.webGlRenderer },
                timezoneId = tzId,
                timezoneOffsetMinutes = tzOffset,
                timezoneGmtBadge = tzGmt,
                timezoneFullName = tzFull,
                localeTag = loc,
            )
        }
    }

    fun effectiveUserAgent(
        config: SpoofConfig,
        desktopUserAgentFallback: Boolean,
        sessionEpoch: Long = 1L,
    ): String {
        if (config.enabled) {
            return resolveIdentity(config, sessionEpoch).userAgent
        }
        return if (desktopUserAgentFallback) {
            SpoofProfile.WINDOWS_GENERIC.userAgent
        } else {
            "Mozilla/5.0 (Android 14; Mobile; rv:128.0) Gecko/128.0 Firefox/128.0"
        }
    }

    /**
     * Generates an idempotent anti-fingerprinting script injected into WebView at page start & finish.
     * Patches Navigator, UserAgentData, Screen/DPR, Date/Intl Timezone (eliminating OS timezone leak),
     * WebRTC/MediaDevices, WebGL, Canvas/Audio noise, Document.referrer, and Battery/Sensors.
     */
    fun buildAntiFingerprintScript(
        config: SpoofConfig,
        sessionEpoch: Long = 1L,
    ): String {
        if (!config.enabled) return ""
        val id = resolveIdentity(config, sessionEpoch)
        val configSignature = "${sessionEpoch}_${id.userAgent.hashCode()}_${id.screenWidth}x${id.screenHeight}_${id.timezoneId}_${id.localeTag}_${config.spoofCanvasAndAudio}_${config.spoofWebGl}_${config.blockWebRtc}_${config.spoofTimezoneUtc}_${config.spoofScreenMetrics}_${config.spoofHardwareStats}_${config.blockSensorsAndBattery}_${config.stripJsReferrer}"
        val noiseSeed = ((sessionEpoch * 2654435761L) ushr 16) and 0x7FFFL

        val sigJson = jsQuote(configSignature)
        val uaJson = jsQuote(id.userAgent)
        val platJson = jsQuote(id.platform)
        val oscpuJson = jsQuote(id.oscpu)
        val vendorJson = jsQuote(id.vendor)
        val glVendorJson = jsQuote(id.webGlVendor)
        val glRendererJson = jsQuote(id.webGlRenderer)
        val tzJson = jsQuote(id.timezoneId)
        val tzGmtJson = jsQuote(id.timezoneGmtBadge)
        val tzFullJson = jsQuote(id.timezoneFullName)
        val localeJson = jsQuote(id.localeTag)
        val langShortJson = jsQuote(id.localeTag.substringBefore('-'))
        val chPlatJson = jsQuote(id.chPlatform)
        val deviceModelJson = jsQuote(if (id.isMobile) id.deviceLabel else "")
        val isFirefox = id.userAgent.contains("Firefox/", ignoreCase = true) || id.userAgent.contains("Safari/604", ignoreCase = true)

        return """
(function() {
  try {
    if (window.__hextorSpoofSig === $sigJson) return;
    window.__hextorSpoofSig = $sigJson;

    const defineRO = (obj, prop, getter) => {
      try {
        Object.defineProperty(obj, prop, {
          get: getter,
          configurable: true
        });
      } catch (_) {}
    };

    const navProto = Navigator.prototype;
    defineRO(navProto, 'userAgent', () => $uaJson);
    defineRO(navProto, 'appVersion', () => $uaJson.replace(/^Mozilla\//, ''));
    defineRO(navProto, 'platform', () => $platJson);
    if ($oscpuJson) {
      defineRO(navProto, 'oscpu', () => $oscpuJson);
    } else {
      defineRO(navProto, 'oscpu', () => undefined);
    }
    defineRO(navProto, 'vendor', () => $vendorJson);
    defineRO(navProto, 'language', () => $localeJson);
    defineRO(navProto, 'languages', () => Object.freeze([$localeJson, $langShortJson]));
    defineRO(navProto, 'webdriver', () => false);
    defineRO(navProto, 'doNotTrack', () => '1');
    defineRO(navProto, 'pdfViewerEnabled', () => ${!id.isMobile});
    defineRO(navProto, 'plugins', () => []);
    defineRO(navProto, 'mimeTypes', () => []);

    if ($isFirefox) {
      defineRO(navProto, 'userAgentData', () => undefined);
      try { Object.defineProperty(window, 'chrome', { get: () => undefined, configurable: true }); } catch (_) {}
    } else if (${config.spoofClientHints}) {
      const chBrands = Object.freeze([
        { brand: 'Chromium', version: '131' },
        { brand: 'Google Chrome', version: '131' },
        { brand: 'Not_A Brand', version: '24' }
      ]);
      const fakeUAData = {
        brands: chBrands,
        mobile: ${id.isMobile},
        platform: $chPlatJson,
        getHighEntropyValues: (hints) => Promise.resolve({
          brands: chBrands,
          mobile: ${id.isMobile},
          platform: $chPlatJson,
          platformVersion: '15.0.0',
          architecture: ${if (id.isMobile) "'arm'" else "'x86'"},
          bitness: '64',
          model: $deviceModelJson,
          uaFullVersion: '131.0.0.0',
          fullVersionList: chBrands
        }),
        toJSON: () => ({ brands: chBrands, mobile: ${id.isMobile}, platform: $chPlatJson })
      };
      defineRO(navProto, 'userAgentData', () => fakeUAData);
    }

    if (${config.spoofHardwareStats}) {
      defineRO(navProto, 'hardwareConcurrency', () => ${id.hardwareConcurrency});
      defineRO(navProto, 'deviceMemory', () => ${id.deviceMemory});
      defineRO(navProto, 'maxTouchPoints', () => ${id.touchPoints});
    }

    if (${config.spoofScreenMetrics}) {
      const scrProto = Screen.prototype;
      defineRO(scrProto, 'width', () => ${id.screenWidth});
      defineRO(scrProto, 'height', () => ${id.screenHeight});
      defineRO(scrProto, 'availWidth', () => ${id.screenWidth});
      defineRO(scrProto, 'availHeight', () => ${if (id.isMobile) id.screenHeight else (id.screenHeight - 40)});
      defineRO(scrProto, 'colorDepth', () => 24);
      defineRO(scrProto, 'pixelDepth', () => 24);
      defineRO(window, 'devicePixelRatio', () => ${id.pixelRatio});
      defineRO(window, 'outerWidth', () => ${id.screenWidth});
      defineRO(window, 'outerHeight', () => ${id.screenHeight});
    }

    if (${config.spoofTimezoneUtc}) {
      const targetTz = $tzJson;
      const targetLoc = $localeJson;
      const tzOffsetMins = ${id.timezoneOffsetMinutes};
      const tzGmt = $tzGmtJson;
      const tzFull = $tzFullJson;

      if (window.Intl && Intl.DateTimeFormat) {
        const NativeDTF = window.__hxNativeDTF || Intl.DateTimeFormat;
        window.__hxNativeDTF = NativeDTF;
        const origResolved = window.__hxOrigResolved || NativeDTF.prototype.resolvedOptions;
        window.__hxOrigResolved = origResolved;

        function WrappedDTF(locales, options) {
          const opts = options ? Object.assign({}, options) : {};
          if (!opts.timeZone) opts.timeZone = targetTz;
          return new NativeDTF(locales || targetLoc, opts);
        }
        WrappedDTF.prototype = NativeDTF.prototype;
        WrappedDTF.supportedLocalesOf = NativeDTF.supportedLocalesOf.bind(NativeDTF);
        try {
          Intl.DateTimeFormat = WrappedDTF;
          NativeDTF.prototype.resolvedOptions = function() {
            const res = origResolved.apply(this, arguments);
            res.timeZone = targetTz;
            res.locale = targetLoc;
            return res;
          };
        } catch (_) {}

        const fmtHeaderDate = (d) => {
          try {
            const parts = new NativeDTF('en-US', {
              timeZone: targetTz,
              weekday: 'short',
              month: 'short',
              day: '2-digit',
              year: 'numeric',
              hour: '2-digit',
              minute: '2-digit',
              second: '2-digit',
              hour12: false
            }).formatToParts(d);
            const map = {};
            parts.forEach(p => { map[p.type] = p.value; });
            return {
              dateStr: map.weekday + ' ' + map.month + ' ' + map.day + ' ' + map.year,
              timeStr: (map.hour === '24' ? '00' : map.hour) + ':' + map.minute + ':' + map.second + ' ' + tzGmt + ' (' + tzFull + ')'
            };
          } catch (_) {
            return null;
          }
        };

        Date.prototype.getTimezoneOffset = function() { return tzOffsetMins; };
        Date.prototype.toString = function() {
          if (isNaN(this.getTime())) return 'Invalid Date';
          const p = fmtHeaderDate(this);
          return p ? (p.dateStr + ' ' + p.timeStr) : this.toUTCString();
        };
        Date.prototype.toTimeString = function() {
          if (isNaN(this.getTime())) return 'Invalid Date';
          const p = fmtHeaderDate(this);
          return p ? p.timeStr : '00:00:00 ' + tzGmt + ' (' + tzFull + ')';
        };
        Date.prototype.toDateString = function() {
          if (isNaN(this.getTime())) return 'Invalid Date';
          const p = fmtHeaderDate(this);
          return p ? p.dateStr : this.toUTCString().slice(0, 16);
        };
        Date.prototype.toLocaleString = function(loc, opts) {
          const o = opts ? Object.assign({}, opts) : {};
          if (!o.timeZone) o.timeZone = targetTz;
          return new NativeDTF(loc || targetLoc, Object.assign({
            year: 'numeric', month: 'numeric', day: 'numeric',
            hour: 'numeric', minute: 'numeric', second: 'numeric'
          }, o)).format(this);
        };
        Date.prototype.toLocaleTimeString = function(loc, opts) {
          const o = opts ? Object.assign({}, opts) : {};
          if (!o.timeZone) o.timeZone = targetTz;
          return new NativeDTF(loc || targetLoc, Object.assign({
            hour: 'numeric', minute: 'numeric', second: 'numeric'
          }, o)).format(this);
        };
        Date.prototype.toLocaleDateString = function(loc, opts) {
          const o = opts ? Object.assign({}, opts) : {};
          if (!o.timeZone) o.timeZone = targetTz;
          return new NativeDTF(loc || targetLoc, Object.assign({
            year: 'numeric', month: 'numeric', day: 'numeric'
          }, o)).format(this);
        };
      }
    }

    if (${config.blockWebRtc}) {
      const blockedRtc = function() {
        throw new DOMException('WebRTC disabled by HexTor privacy shield', 'NotAllowedError');
      };
      try {
        Object.defineProperty(window, 'RTCPeerConnection', { get: () => undefined, configurable: true });
        Object.defineProperty(window, 'webkitRTCPeerConnection', { get: () => undefined, configurable: true });
        Object.defineProperty(window, 'mozRTCPeerConnection', { get: () => undefined, configurable: true });
        Object.defineProperty(window, 'RTCDataChannel', { get: () => undefined, configurable: true });
        Object.defineProperty(window, 'RTCSessionDescription', { get: () => undefined, configurable: true });
        Object.defineProperty(window, 'RTCIceCandidate', { get: () => undefined, configurable: true });
        Object.defineProperty(window, 'MediaStreamTrack', { get: () => undefined, configurable: true });
        defineRO(navProto, 'mediaDevices', () => undefined);
        defineRO(navProto, 'getUserMedia', () => undefined);
        defineRO(navProto, 'webkitGetUserMedia', () => undefined);
        defineRO(navProto, 'mozGetUserMedia', () => undefined);
      } catch (_) {
        window.RTCPeerConnection = blockedRtc;
      }
    }

    if (${config.stripJsReferrer}) {
      try {
        Object.defineProperty(Document.prototype, 'referrer', { get: () => '', configurable: true });
        if (document.head && !document.querySelector('meta[name="referrer"]')) {
          const m = document.createElement('meta');
          m.name = 'referrer';
          m.content = 'no-referrer';
          document.head.appendChild(m);
        }
      } catch (_) {}
    }

    if (${config.spoofWebGl}) {
      const patchGl = (proto) => {
        if (!proto || !proto.getParameter) return;
        const orig = proto.getParameter;
        proto.getParameter = function(param) {
          if (param === 37445) return $glVendorJson;
          if (param === 37446) return $glRendererJson;
          return orig.apply(this, arguments);
        };
      };
      if (window.WebGLRenderingContext) patchGl(WebGLRenderingContext.prototype);
      if (window.WebGL2RenderingContext) patchGl(WebGL2RenderingContext.prototype);
    }

    if (${config.spoofCanvasAndAudio}) {
      const delta = (($noiseSeed % 3) + 1);
      const origGetImageData = CanvasRenderingContext2D.prototype.getImageData;
      CanvasRenderingContext2D.prototype.getImageData = function() {
        const img = origGetImageData.apply(this, arguments);
        if (img && img.data && img.data.length >= 4) {
          img.data[0] = (img.data[0] ^ delta) & 255;
        }
        return img;
      };
      const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
      HTMLCanvasElement.prototype.toDataURL = function() {
        try {
          const ctx = this.getContext('2d');
          if (ctx && this.width > 0 && this.height > 0) {
            ctx.fillStyle = 'rgba(0,0,0,0.004)';
            ctx.fillRect(0, 0, 1, 1);
          }
        } catch (_) {}
        return origToDataURL.apply(this, arguments);
      };
      if (window.AudioBuffer && AudioBuffer.prototype.getChannelData) {
        const origCh = AudioBuffer.prototype.getChannelData;
        AudioBuffer.prototype.getChannelData = function() {
          const arr = origCh.apply(this, arguments);
          if (arr && arr.length > 0) arr[0] = arr[0] + (($noiseSeed % 7) * 1e-7);
          return arr;
        };
      }
    }

    if (${config.blockSensorsAndBattery}) {
      try {
        defineRO(navProto, 'getBattery', () => undefined);
        defineRO(navProto, 'connection', () => undefined);
        defineRO(navProto, 'bluetooth', () => undefined);
        defineRO(navProto, 'usb', () => undefined);
        if (navProto.geolocation) {
          navProto.geolocation.getCurrentPosition = (_, err) => err && err({ code: 1, message: 'Blocked' });
          navProto.geolocation.watchPosition = (_, err) => { err && err({ code: 1, message: 'Blocked' }); return 0; };
        }
      } catch (_) {}
    }
  } catch (_) {}
})();
        """.trimIndent()
    }

    fun buildLiveEnvironmentProbeScript(): String = """
(function() {
  try {
    let glV = 'n/a', glR = 'n/a';
    try {
      const c = document.createElement('canvas');
      const gl = c.getContext('webgl') || c.getContext('experimental-webgl');
      if (gl) { glV = gl.getParameter(37445); glR = gl.getParameter(37446); }
    } catch (_) {}
    const dtf = Intl.DateTimeFormat().resolvedOptions();
    return JSON.stringify({
      userAgent: navigator.userAgent,
      platform: navigator.platform,
      vendor: navigator.vendor,
      language: navigator.language,
      languages: (navigator.languages || []).join(','),
      cores: String(navigator.hardwareConcurrency),
      memory: String(navigator.deviceMemory),
      touchPoints: String(navigator.maxTouchPoints),
      screen: screen.width + 'x' + screen.height,
      dpr: String(window.devicePixelRatio),
      dateString: new Date().toString(),
      intlTimeZone: dtf.timeZone,
      tzOffset: String(new Date().getTimezoneOffset()),
      glVendor: String(glV),
      glRenderer: String(glR),
      webRtc: typeof window.RTCPeerConnection,
      mediaDevices: typeof navigator.mediaDevices,
      userAgentData: navigator.userAgentData ? JSON.stringify(navigator.userAgentData.toJSON()) : 'undefined',
      batteryApi: typeof navigator.getBattery,
      connectionApi: typeof navigator.connection,
      referrer: document.referrer
    });
  } catch (e) {
    return '{}';
  }
})();
    """.trimIndent()

    private fun jsQuote(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
        return "\"$escaped\""
    }
}
