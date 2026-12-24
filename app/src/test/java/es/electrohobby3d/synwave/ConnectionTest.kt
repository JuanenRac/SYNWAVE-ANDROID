// =============================================================================
// SYNWAVE - ConnectionTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionTest {
    private val answer = Answer(Path.ETHERNET, "0.0.1")

    @Test
    fun criticalOrdersNeedALiveConnection() {
        Connection.entries.forEach { assertEquals(it == Connection.CONNECTED, canSendCritical(it)) }
    }

    @Test
    fun nothingConfiguredIsNeverConnected() {
        val tracker = LinkTracker()
        tracker.succeeded(tracker.begin(), answer, 0)
        assertEquals(Connection.NOT_CONFIGURED, tracker.view(false, 0).connection)
    }

    @Test
    fun anAnswerGetsOld() {
        val tracker = LinkTracker()
        assertEquals(Connection.CONNECTING, tracker.view(true, 0).connection)
        tracker.succeeded(tracker.begin(), answer, 1_000)
        assertEquals(Connection.CONNECTED, tracker.view(true, 1_000 + STALE_AFTER_MS).connection)
        val old = tracker.view(true, 1_001 + STALE_AFTER_MS)
        assertEquals(Connection.STALE, old.connection)
        assertEquals(STALE_AFTER_MS + 1, old.ageMs)
        assertFalse(canSendCritical(old.connection))
    }

    @Test
    fun aFailureCutsTheConnectionAtOnceAndKeepsTheAgeOfTheOldAnswer() {
        val tracker = LinkTracker()
        tracker.succeeded(tracker.begin(), answer, 0)
        tracker.failed(tracker.begin(), Failure.UNREACHABLE)
        val view = tracker.view(true, 500)
        assertEquals(Connection.NOT_CONNECTED, view.connection)
        assertEquals(500L, view.ageMs)
        assertEquals(Failure.UNREACHABLE, view.failure)
        tracker.succeeded(tracker.begin(), answer, 600)
        assertTrue(canSendCritical(tracker.view(true, 600).connection))
    }

    @Test
    fun aResultForOtherSettingsIsDropped() {
        val tracker = LinkTracker()
        val before = tracker.begin()
        tracker.reset()
        tracker.succeeded(before, answer, 0)
        tracker.failed(before, Failure.CERTIFICATE)
        val view = tracker.view(true, 0)
        assertEquals(Connection.CONNECTING, view.connection)
        assertNull(view.failure)
    }
}
