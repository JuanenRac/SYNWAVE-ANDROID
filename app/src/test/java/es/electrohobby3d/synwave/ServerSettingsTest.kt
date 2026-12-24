// =============================================================================
// SYNWAVE - ServerSettingsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerSettingsTest {
    private val pin = "ab".repeat(32)

    @Test
    fun addressesAsTyped() {
        assertEquals(Address("synwave.local", HTTPS_PORT), parseAddress(" synwave.local "))
        assertEquals(Address("192.0.2.10", 8443), parseAddress("192.0.2.10:8443"))
        assertEquals(Address("192.0.2.10", 8443), parseAddress("HTTPS://192.0.2.10:8443/"))
        assertEquals(Address("[2001:db8::1]", 8443), parseAddress("[2001:db8::1]:8443"))
        assertEquals("https://192.0.2.10:8443/api/health", parseAddress("192.0.2.10:8443")!!.url("/api/health"))
    }

    @Test
    fun onlyHttpsAndNothingElseInTheAddress() {
        listOf(
            "", "  ", "http://192.0.2.10", "ws://192.0.2.10", "192.0.2.10/path", "user@192.0.2.10", "192.0.2.10?a=1",
            "192.0.2.10#a", "a b", "192.0.2.10:0", "192.0.2.10:65536", "192.0.2.10:", "host:port",
        ).forEach { assertNull(it, parseAddress(it)) }
    }

    @Test
    fun fingerprints() {
        assertEquals(pin, parseFingerprint(List(32) { "AB" }.joinToString(":")))
        assertNull(parseFingerprint("ab".repeat(31)))
        assertNull(parseFingerprint("zz".repeat(32)))
    }

    @Test
    fun theFactorySettingsConnectNowhere() {
        assertEquals(PathChoice.AUTO, ServerSettings().choice)
        assertTrue(endpoints(ServerSettings()).isEmpty())
    }

    @Test
    fun automaticTriesTheEquipmentNetworkFirst() {
        val both = ServerSettings("192.0.2.10", "192.0.2.20", pin)
        assertEquals(listOf(Path.ETHERNET, Path.SCREEN_WIFI), endpoints(both).map { it.path })
        assertEquals(listOf(Path.ETHERNET), endpoints(both.copy(choice = PathChoice.ETHERNET)).map { it.path })
        assertEquals(listOf(Path.SCREEN_WIFI), endpoints(both.copy(choice = PathChoice.SCREEN_WIFI)).map { it.path })
    }

    @Test
    fun theWifiOfTheScreenNeedsAFingerprint() {
        val settings = ServerSettings("192.0.2.10", "192.0.2.20")
        assertEquals(listOf(Path.ETHERNET), endpoints(settings).map { it.path })
        assertNull(endpoints(settings).single().fingerprint)
    }

    @Test
    fun settingsAreTheSameAfterBeingSaved() {
        val settings = ServerSettings("192.0.2.10", "192.0.2.20", pin, PathChoice.SCREEN_WIFI)
        assertEquals(settings, settingsOf(ProfileBook.decode(ProfileBook().update(profileOf("Site", settings)).encode())!!.current))
        assertEquals(ServerSettings(), settingsOf(Profile("")))
        assertEquals("https://192.0.2.10:443", targetOf(endpoints(settings.copy(choice = PathChoice.AUTO)).first()).base)
    }

    @Test
    fun aFingerprintWrittenWrongStopsBothPaths() {
        assertTrue(endpoints(ServerSettings("192.0.2.10", "192.0.2.20", "1234")).isEmpty())
    }
}
