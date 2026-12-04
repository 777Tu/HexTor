package com.example

import com.example.data.preferences.SearchEngineOption
import com.example.nativebridge.OnionNativeEngine
import com.example.privacy.SpoofConfig
import com.example.privacy.SpoofProfile
import com.example.privacy.WebSpoofingEngine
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
        // Toracle v3 .onion search engine
        assertTrue(
            OnionNativeEngine.validateOnionAddress(
                "toraclexbx3ue32up7wnwkkiqrn3mndh2wvljjej5trspwxv24zzxyid.onion",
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
    fun spoofEngineMasksAndroidUserAgentByDefault() {
        val defaultConfig = SpoofConfig()
        val ua = WebSpoofingEngine.effectiveUserAgent(defaultConfig, desktopUserAgentFallback = false)
        assertTrue(ua.contains("Linux x86_64"))
        assertFalse(ua.contains("Android"))

        val script = WebSpoofingEngine.buildAntiFingerprintScript(defaultConfig, sessionEpoch = 2L)
        assertTrue(script.contains("RTCPeerConnection"))
        assertTrue(script.contains("hardwareConcurrency"))
        assertTrue(script.contains("toDataURL"))
    }

    @Test
    fun toracleOnionSearchEngineConfigured() {
        val url = SearchEngineOption.TORACLE_ONION.templateUrl
        assertTrue(url.contains("toraclexbx3ue32up7wnwkkiqrn3mndh2wvljjej5trspwxv24zzxyid.onion"))
        val randomized = WebSpoofingEngine.resolveEffectiveProfile(
            SpoofConfig(profile = SpoofProfile.RANDOMIZED_SESSION),
            sessionEpoch = 2L,
        )
        assertTrue(randomized == SpoofProfile.WINDOWS_GENERIC)
    }
}
