package com.example

import com.example.nativebridge.OnionNativeEngine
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
        assertFalse(OnionNativeEngine.validateOnionAddress("example.com"))
        assertFalse(OnionNativeEngine.validateOnionAddress("short123.onion"))
    }

    @Test
    fun verifiesOnionCellWrapAndPeelRoundtrip() {
        assertTrue(OnionNativeEngine.runOnionCellSelfTest("DEEPONION_UNIT_TEST"))
    }
}
