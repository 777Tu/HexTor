package com.example

import com.example.ai.MultiModelAiClient
import com.example.ai.PageSnapshot
import com.example.ai.SiteContentExtractor
import com.example.ai.SiteContextBundle
import com.example.ai.SubLinkSnippet
import com.example.data.preferences.SearchEngineOption
import com.example.nativebridge.OnionNativeEngine
import com.example.privacy.SpoofConfig
import com.example.privacy.SpoofProfile
import com.example.privacy.WebSpoofingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnionEngineUnitTest {
    @Test
    fun validatesTorV3OnionAddressCorrectly() {
        // Real DuckDuckGo v3 .onion address (56 base32 chars, version byte 0x03)
        assertTrue(
            OnionNativeEngine.validateOnionAddress(
                "duckduckgogg42xjoc72x3sjasowoarfbgcmvfimaftt6twagswzczad.onion",
            ),
        )
        // User-added .onion v3 search engines
        assertTrue(
            OnionNativeEngine.validateOnionAddress(
                "search7tdrcvri22rieiwgi5g46qnwsesvnubqav2xakhezv4hjzkkad.onion",
            ),
        )
        assertTrue(
            OnionNativeEngine.validateOnionAddress(
                "xmh57jrkl3bjd67wcdh65dnfarhmlf2rt2nssvfz5ep76uvglls6zbyd.onion",
            ),
        )
        assertTrue(
            OnionNativeEngine.validateOnionAddress(
                "toraclexbx3ue32up7wnwkkiqrn3mndh2wvljjej5trspwxv24zzxyid.onion",
            ),
        )
        assertTrue(
            OnionNativeEngine.validateOnionAddress(
                "3bbad7fauom4d6sgppalyqddsqbf5u5p56b5k5uk2zxsy3d6ey2jobad.onion",
            ),
        )
        assertFalse(OnionNativeEngine.validateOnionAddress("example.com"))
        assertFalse(OnionNativeEngine.validateOnionAddress("short123.onion"))
    }

    @Test
    fun verifiesOnionCellWrapAndPeelRoundtrip() {
        assertTrue(OnionNativeEngine.runOnionCellSelfTest("HEXTOR_UNIT_TEST"))
    }

    @Test
    fun spoofEngineMasksAndroidUserAgentAndPatchesTimezoneLeaks() {
        val defaultConfig = SpoofConfig()
        val ua = WebSpoofingEngine.effectiveUserAgent(defaultConfig, desktopUserAgentFallback = false)
        assertTrue(ua.contains("Linux x86_64"))
        assertFalse(ua.contains("Android"))

        val script = WebSpoofingEngine.buildAntiFingerprintScript(defaultConfig, sessionEpoch = 2L)
        assertTrue(script.contains("RTCPeerConnection"))
        assertTrue(script.contains("mediaDevices"))
        assertTrue(script.contains("hardwareConcurrency"))
        assertTrue(script.contains("toDataURL"))
        assertTrue(script.contains("Date.prototype.toTimeString"))
        assertTrue(script.contains("Date.prototype.toString"))
        assertTrue(script.contains("no-referrer"))
    }

    @Test
    fun customManualPhoneAndPresetsResolveCleanly() {
        val manual = SpoofConfig(
            profile = SpoofProfile.CUSTOM_MANUAL,
            customDeviceName = "Nothing Phone (2)",
            customScreenWidth = 412,
            customScreenHeight = 919,
            customPixelRatio = 3.0f,
            timezoneId = "America/New_York",
            localeTag = "en-US",
        )
        val identity = WebSpoofingEngine.resolveIdentity(manual, sessionEpoch = 1L)
        assertEquals("Nothing Phone (2)", identity.deviceLabel)
        assertEquals(412, identity.screenWidth)
        assertEquals(919, identity.screenHeight)
        assertTrue(identity.userAgent.contains("Nothing Phone (2)"))
        assertEquals("America/New_York", identity.timezoneId)
        assertEquals(300, identity.timezoneOffsetMinutes)

        val iphone = WebSpoofingEngine.resolveIdentity(
            SpoofConfig(profile = SpoofProfile.IPHONE_16_PRO_MAX),
            sessionEpoch = 1L,
        )
        assertEquals("iPhone", iphone.platform)
        assertEquals(430, iphone.screenWidth)
    }

    @Test
    fun torSearchEnginesConfiguredProperly() {
        assertTrue(SearchEngineOption.DEEP_SEARCH.homeUrl.contains("search7tdrcvri22rieiwgi5g46qnwsesvnubqav2xakhezv4hjzkkad.onion"))
        assertTrue(SearchEngineOption.TORCH.homeUrl.contains("xmh57jrkl3bjd67wcdh65dnfarhmlf2rt2nssvfz5ep76uvglls6zbyd.onion"))
        assertTrue(SearchEngineOption.TOR66.homeUrl.contains("tor66.net"))
        assertTrue(SearchEngineOption.TORACLE_ONION.templateUrl.contains("toraclexbx3ue32up7wnwkkiqrn3mndh2wvljjej5trspwxv24zzxyid.onion"))
        assertTrue(SearchEngineOption.ONIONLAND.homeUrl.contains("3bbad7fauom4d6sgppalyqddsqbf5u5p56b5k5uk2zxsy3d6ey2jobad.onion"))

        val randomized = WebSpoofingEngine.resolveEffectiveProfile(
            SpoofConfig(profile = SpoofProfile.RANDOMIZED_SESSION),
            sessionEpoch = 2L,
        )
        assertTrue(randomized == SpoofProfile.WINDOWS_GENERIC)
    }

    @Test
    fun stripsHtmlAndBuildsSiteIntelSystemPrompt() {
        val cleaned = SiteContentExtractor.stripHtmlToText(
            "<html><head><script>alert(1)</script><style>.x{}</style></head><body><h1>Dark&amp;Safe</h1><p>PGP &quot;Key&quot;</p></body></html>",
        )
        assertEquals("Dark&Safe PGP \"Key\"", cleaned)

        val bundle = SiteContextBundle(
            snapshot = PageSnapshot(
                url = "http://examplev3.onion/",
                title = "Example Portal",
                metaDescription = "Portal home",
                visibleText = "Welcome to portal",
                formSignals = "forms=1, passwordInputs=1, hiddenInputs=0",
                externalScripts = "",
                prioritizedSubLinks = listOf("http://examplev3.onion/escrow"),
            ),
            headersPreview = "HTTP/1.1 200 OK",
            subLinks = listOf(
                SubLinkSnippet(
                    url = "http://examplev3.onion/escrow",
                    title = "Escrow Rules",
                    snippet = "Multisig only, verify PGP.",
                ),
            ),
        )
        val prompt = MultiModelAiClient.buildSystemPrompt(bundle)
        assertTrue(prompt.contains("Example Portal"))
        assertTrue(prompt.contains("Escrow Rules"))
        assertTrue(prompt.contains("Scam, Phishing & Safety Risk Assessment"))
    }
}
