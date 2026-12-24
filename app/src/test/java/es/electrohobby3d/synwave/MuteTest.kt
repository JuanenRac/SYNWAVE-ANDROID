// =============================================================================
// SYNWAVE - MuteTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MuteTest {
    private fun view(data: String) = muteOfTransmitter("""{"status":"ok","data":$data}""")

    private fun request(status: String, rf: String = "MUTED") = view("""{"rf_condition":"$rf","mute_request":{"status":"$status"}}""")

    @Test
    fun theStateIsWhatTheServerSays() {
        assertEquals(Mute.REQUESTED, request("REQUESTED", "UNKNOWN"))
        assertEquals(Mute.CONFIRMED, request("CONFIRMED"))
        assertEquals(Mute.UNCONFIRMED, request("UNCONFIRMED"))
        assertEquals(Mute.UNCONFIRMED, request("CONFIRMED", "ACTIVE"))
    }

    @Test
    fun missingDataIsNeverAConfirmation() {
        assertEquals(Mute.NO_REPORT, view("""{"rf_condition":"MUTED"}"""))
        assertEquals(Mute.UNKNOWN, request("DONE"))
        assertEquals(Mute.UNKNOWN, view("""{"mute_request":null}"""))
        assertEquals(Mute.UNKNOWN, muteOfTransmitter("<html></html>"))
        assertEquals(Mute.UNKNOWN, muteOfTransmitter("""{"status":"error"}"""))
    }

    @Test
    fun aConfirmationDoesNotOutliveTheConnection() {
        val tracker = LinkTracker()
        tracker.succeeded(tracker.begin(), Answer(Path.ETHERNET, "0.0.1", Mute.CONFIRMED), 0)
        assertEquals(Mute.CONFIRMED, tracker.view(true, 0).mute)
        assertEquals(Mute.UNKNOWN, tracker.view(true, STALE_AFTER_MS + 1).mute)
        tracker.failed(tracker.begin(), Failure.UNREACHABLE)
        assertEquals(Mute.UNKNOWN, tracker.view(true, 0).mute)
    }

    @Test
    fun aTokenTravelsInAHeader() {
        assertTrue(isToken("abc-DEF_123"))
        assertFalse(isToken("two words"))
        assertFalse(isToken("line\nbreak"))
        assertFalse(isToken(""))
    }
}
