// =============================================================================
// SYNWAVE - HandoffTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

class HandoffTest {
    private val pin = "ab".repeat(32)
    private val session = Session(Target("https://radio.lan:8471", pin), "sample-value", "Ana", "admin", false)

    private class FakeGateway(var found: List<Watch>? = listOf(Watch("w1", "Watch")), var keeps: Boolean = true) : WatchGateway {
        val sent = mutableListOf<ByteArray>()
        val revoked = mutableListOf<Long>()
        override fun watches() = found
        override fun send(watch: Watch, message: ByteArray): Boolean {
            sent += message
            return keeps
        }

        override fun revoke(at: Long) {
            revoked += at
        }
    }

    private var time = 1_000L
    private val queue = ArrayDeque<Runnable>()
    private val gateway = FakeGateway()
    private val now = HandoffController(gateway, Executor { it.run() }, { time++ })
    private val later = HandoffController(gateway, Executor { queue.addLast(it) }, { time++ })

    private fun runQueue() {
        while (queue.isNotEmpty()) queue.removeFirst().run()
    }

    @Test
    fun theMessageCarriesTheAddressTheFingerprintAndTheSessionAndNothingElse() {
        val json = JSONObject(String(handoffMessage(session, 5L)!!))
        assertEquals(setOf("v", "address", "fingerprint", "token", "issued"), json.keys().asSequence().toSet())
        assertEquals("https://radio.lan:8471", json.getString("address"))
        assertEquals(pin, json.getString("fingerprint"))
        assertEquals("sample-value", json.getString("token"))
        assertEquals(5L, json.getLong("issued"))
    }

    @Test
    fun withoutAFingerprintNothingIsOffered() {
        val open = session.copy(target = Target("https://radio.lan:8471"))
        assertNull(handoffMessage(open, 1L))
        now.look(open)
        assertEquals(Handover.IDLE, now.state)
    }

    @Test
    fun nothingLeavesThePhoneBeforeTheConfirmation() {
        now.look(session)
        assertEquals(Handover.CONFIRM, now.state)
        assertTrue(gateway.sent.isEmpty())
        now.confirm(session)
        assertEquals(Handover.SENT, now.state)
        assertEquals(1, gateway.sent.size)
    }

    @Test
    fun sayingNoOrAnotherSessionSendsNothing() {
        now.look(session)
        now.cancel()
        now.confirm(session)
        now.look(session)
        now.confirm(session.copy())
        now.look(session)
        now.confirm(null)
        assertTrue(gateway.sent.isEmpty())
        assertEquals(Handover.IDLE, now.state)
    }

    @Test
    fun noWatchNoDataLayerAndARefusalAreTold() {
        gateway.found = emptyList()
        now.look(session)
        assertEquals(Handover.NO_WATCH, now.state)
        gateway.found = null
        now.look(session)
        assertEquals(Handover.UNAVAILABLE, now.state)
        gateway.found = listOf(Watch("w1", "Watch"))
        gateway.keeps = false
        now.look(session)
        now.confirm(session)
        assertEquals(Handover.FAILED, now.state)
    }

    @Test
    fun endingTheSessionOrdersTheWatchToEraseIt() {
        now.look(session)
        now.confirm(session)
        val issued = JSONObject(String(gateway.sent.single())).getLong("issued")
        now.ended()
        assertEquals(Handover.IDLE, now.state)
        assertTrue(gateway.revoked.single() > issued)
    }

    @Test
    fun signingOutBeforeTheMessageLeavesStopsIt() {
        later.look(session)
        runQueue()
        later.confirm(session)
        later.ended()
        runQueue()
        assertTrue(gateway.sent.isEmpty())
        assertEquals(1, gateway.revoked.size)
        assertEquals(Handover.IDLE, later.state)
    }
}
