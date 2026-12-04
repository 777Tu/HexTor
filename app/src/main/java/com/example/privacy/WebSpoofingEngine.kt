package com.example.privacy

enum class SpoofProfile(
    val label: String,
    val description: String,
    val userAgent: String,
    val platform: String,
    val oscpu: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val hardwareConcurrency: Int,
    val deviceMemory: Int,
    val webGlVendor: String,
    val webGlRenderer: String,
) {
    TOR_LINUX_DESKTOP(
        label = "Tor Linux x86_64 (Default)",
        description = "Masks phone as generic Tor Browser 128 ESR on Linux x86_64 (1366x768, UTC)",
        userAgent = "Mozilla/5.0 (X11; Linux x86_64; rv:128.0) Gecko/20100101 Firefox/128.0",
        platform = "Linux x86_64",
        oscpu = "Linux x86_64",
        screenWidth = 1366,
        screenHeight = 768,
        hardwareConcurrency = 4,
        deviceMemory = 8,
        webGlVendor = "Mesa",
        webGlRenderer = "ANGLE (Mesa, llvmpipe, OpenGL 4.5)",
    ),
    WINDOWS_GENERIC(
        label = "Windows 11 Firefox ESR",
        description = "Masks phone as generic Windows 11 desktop workstation (1920x1080, UTC)",
        userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0",
        platform = "Win32",
        oscpu = "Windows NT 10.0; Win64; x64",
        screenWidth = 1920,
        screenHeight = 1080,
        hardwareConcurrency = 8,
        deviceMemory = 8,
        webGlVendor = "Google Inc. (Microsoft)",
        webGlRenderer = "ANGLE (Microsoft, Microsoft Basic Render Driver Direct3D11 vs_5_0 ps_5_0)",
    ),
    MACOS_GENERIC(
        label = "macOS Intel Firefox ESR",
        description = "Masks phone as generic macOS Intel browser (1440x900, UTC)",
        userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10.15; rv:128.0) Gecko/20100101 Firefox/128.0",
        platform = "MacIntel",
        oscpu = "Intel Mac OS X 10.15",
        screenWidth = 1440,
        screenHeight = 900,
        hardwareConcurrency = 8,
        deviceMemory = 16,
        webGlVendor = "Apple Inc.",
        webGlRenderer = "Apple GPU",
    ),
    RANDOMIZED_SESSION(
        label = "Randomized Per-Session",
        description = "Rotates spoofed OS, viewport & hardware profile every session/burn",
        userAgent = "Mozilla/5.0 (X11; Linux x86_64; rv:128.0) Gecko/20100101 Firefox/128.0",
        platform = "Linux x86_64",
        oscpu = "Linux x86_64",
        screenWidth = 1280,
        screenHeight = 720,
        hardwareConcurrency = 4,
        deviceMemory = 4,
        webGlVendor = "Mesa",
        webGlRenderer = "ANGLE (Mesa, llvmpipe, OpenGL 4.5)",
    ),
}

data class SpoofConfig(
    val enabled: Boolean = true,
    val profile: SpoofProfile = SpoofProfile.TOR_LINUX_DESKTOP,
    val spoofCanvasAndAudio: Boolean = true,
    val spoofWebGl: Boolean = true,
    val blockWebRtc: Boolean = true,
    val spoofTimezoneUtc: Boolean = true,
    val spoofScreenMetrics: Boolean = true,
    val spoofHardwareStats: Boolean = true,
    val blockSensorsAndBattery: Boolean = true,
)

object WebSpoofingEngine {

    fun resolveEffectiveProfile(config: SpoofConfig, sessionEpoch: Long): SpoofProfile {
        if (config.profile != SpoofProfile.RANDOMIZED_SESSION) return config.profile
        val pool = listOf(
            SpoofProfile.TOR_LINUX_DESKTOP,
            SpoofProfile.WINDOWS_GENERIC,
            SpoofProfile.MACOS_GENERIC,
        )
        val idx = ((sessionEpoch.coerceAtLeast(1L) - 1L) % pool.size).toInt()
        return pool[idx]
    }

    fun effectiveUserAgent(
        config: SpoofConfig,
        desktopUserAgentFallback: Boolean,
        sessionEpoch: Long = 1L,
    ): String {
        if (config.enabled) {
            return resolveEffectiveProfile(config, sessionEpoch).userAgent
        }
        return if (desktopUserAgentFallback) {
            SpoofProfile.WINDOWS_GENERIC.userAgent
        } else {
            "Mozilla/5.0 (Android 14; Mobile; rv:128.0) Gecko/128.0 Firefox/128.0"
        }
    }

    /**
     * Generates an idempotent anti-fingerprinting script injected into WebView at page start & finish.
     * Masks Android phone model, hardware concurrency, RAM, GPU, WebRTC IP leaks, canvas/audio hash,
     * Client Hints (userAgentData), timezone, and motion/battery sensors.
     */
    fun buildAntiFingerprintScript(
        config: SpoofConfig,
        sessionEpoch: Long = 1L,
    ): String {
        if (!config.enabled) return ""
        val prof = resolveEffectiveProfile(config, sessionEpoch)
        val noiseSeed = ((sessionEpoch * 2654435761L) ushr 16) and 0x7FFFL
        val uaJson = jsQuote(prof.userAgent)
        val platJson = jsQuote(prof.platform)
        val oscpuJson = jsQuote(prof.oscpu)
        val glVendorJson = jsQuote(prof.webGlVendor)
        val glRendererJson = jsQuote(prof.webGlRenderer)

        return """
(function() {
  try {
    if (window.__hextorSpoofEpoch === $sessionEpoch) return;
    window.__hextorSpoofEpoch = $sessionEpoch;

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
    defineRO(navProto, 'oscpu', () => $oscpuJson);
    defineRO(navProto, 'vendor', () => '');
    defineRO(navProto, 'language', () => 'en-US');
    defineRO(navProto, 'languages', () => Object.freeze(['en-US', 'en']));
    defineRO(navProto, 'webdriver', () => false);
    defineRO(navProto, 'doNotTrack', () => '1');
    try {
      Object.defineProperty(navProto, 'userAgentData', { get: () => undefined, configurable: true });
    } catch (_) {}

    if (${config.spoofHardwareStats}) {
      defineRO(navProto, 'hardwareConcurrency', () => ${prof.hardwareConcurrency});
      defineRO(navProto, 'deviceMemory', () => ${prof.deviceMemory});
      defineRO(navProto, 'maxTouchPoints', () => 0);
    }

    if (${config.spoofScreenMetrics}) {
      const scrProto = Screen.prototype;
      defineRO(scrProto, 'width', () => ${prof.screenWidth});
      defineRO(scrProto, 'height', () => ${prof.screenHeight});
      defineRO(scrProto, 'availWidth', () => ${prof.screenWidth});
      defineRO(scrProto, 'availHeight', () => ${prof.screenHeight - 40});
      defineRO(scrProto, 'colorDepth', () => 24);
      defineRO(scrProto, 'pixelDepth', () => 24);
      defineRO(window, 'devicePixelRatio', () => 1);
      defineRO(window, 'outerWidth', () => ${prof.screenWidth});
      defineRO(window, 'outerHeight', () => ${prof.screenHeight});
    }

    if (${config.spoofTimezoneUtc}) {
      Date.prototype.getTimezoneOffset = function() { return 0; };
      if (window.Intl && Intl.DateTimeFormat) {
        const origResolved = Intl.DateTimeFormat.prototype.resolvedOptions;
        Intl.DateTimeFormat.prototype.resolvedOptions = function() {
          const res = origResolved.apply(this, arguments);
          res.timeZone = 'UTC';
          res.locale = 'en-US';
          return res;
        };
      }
    }

    if (${config.blockWebRtc}) {
      const blockedRtc = function() {
        throw new DOMException('WebRTC disabled by HexTor privacy shield', 'NotAllowedError');
      };
      try {
        window.RTCPeerConnection = blockedRtc;
        window.webkitRTCPeerConnection = blockedRtc;
        window.mozRTCPeerConnection = blockedRtc;
        window.RTCDataChannel = blockedRtc;
        if (navigator.mediaDevices) {
          navigator.mediaDevices.enumerateDevices = () => Promise.resolve([]);
          navigator.mediaDevices.getUserMedia = () => Promise.reject(new DOMException('Disabled', 'NotAllowedError'));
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

    private fun jsQuote(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
        return "\"$escaped\""
    }
}
