// =============================================================================
// SYNWAVE - EquipmentTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Tests of continuity, the recorder, the black box, the roles and the plan of RDS2: what is read and what is sent.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import es.electrohobby3d.synwave.network.Target
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CONTINUITY = """{"enabled":true,"available":true,"link":"ok","resume":{"state":"offered","reason":"mains back"},
"standby":null,"was_on_air_at_cut":true,"peer_alarm":"PEER_LOST","take":{"orders":[],"arm_enabled":false},
"peer":{"receives":true,"sends":false,"sent_ok":null,"last_report_at":null},"simulated":true}"""

private const val BOX = """{"enabled":true,"readable":true,"captures":[{"id":"c1","cause":"PA","complete":false,"bytes":2048,
"written_at":"2030-01-01T00:00:00Z","kept":false}],"supervisor":{"last":"c1","capturing":false,"write_errors":2}}"""

private const val RECORDER = """{"enabled":true,"link":"ok","mark_alarms":true,"marks_lost":0,"bytes":10,"dropped_bytes":null}"""

private class EquipmentFake : StationApi(Http { _, _ -> null }) {
    var lost = false
    val orders = mutableListOf<Pair<String, String>>()
    val reads = mutableListOf<String>()

    override fun read(target: Target, bearer: String, route: String): Answered<Envelope> {
        reads.add(route)
        if (lost) return Answered.None(Lost.UNREACHABLE)
        val data = when (route.substringBefore('?')) {
            "/api/v1/me" -> """{"actor":"e","role":"engineer","permissions":["read","acknowledge"]}"""
            "/api/continuity" -> CONTINUITY
            "/api/recorder" -> RECORDER
            "/api/blackbox" -> BOX
            "/api/recorder/list" -> """{"items":[{"file":"a.flac","stream":"audio","start_ms":5,"end_ms":null,"bytes":3}],"next_from_ms":9}"""
            "/api/recorder/marks" -> """{"items":[{"t_ms":7,"source":"e","text":"x"}]}"""
            else -> "{}"
        }
        return Answered.Ok(Envelope(JSONObject(data), "boot"))
    }

    override fun station(target: Target, bearer: String, route: String, body: String): Answered<Envelope> {
        orders.add(route to body)
        return Answered.Ok(Envelope(JSONObject("{}"), "boot"))
    }
}

class EquipmentTest {
    private val api = EquipmentFake()
    private val controller = EquipmentController(api, { it.run() }, { 3_600_000L * 10 }).also {
        it.use(Access(Target("https://192.168.1.2:443"), "t", true))
    }

    @Test
    fun `an offer is read and nothing is taken from here`() {
        controller.refreshContinuity()
        val read = controller.continuity!!
        assertEquals("offered", read.resume!!.state)
        assertNull(read.standby)
        assertNull(read.sentOk)
        assertFalse(read.armEnabled)
        assertEquals("PEER_LOST", read.peerAlarm)
        assertTrue(api.orders.isEmpty())
    }

    @Test
    fun `what cannot be reached is not kept as current`() {
        controller.refreshContinuity()
        api.lost = true
        controller.refreshContinuity()
        assertNull(controller.continuity)
        assertEquals(Notice.UNREACHABLE, controller.notice)
        api.lost = false
        controller.refreshContinuity()
        assertNull(controller.notice)
    }

    @Test
    fun `the changes are off until switched on`() {
        controller.refreshRecorder()
        controller.addMark("x")
        controller.keepCapture("c1", true)
        assertTrue(api.orders.isEmpty())
        controller.allows = { true }
        controller.addMark("  note ")
        controller.keepCapture("c1", true)
        controller.keepCapture("other", true)
        assertEquals(listOf("/api/recorder/mark", "/api/blackbox/c1/keep"), api.orders.map { it.first })
        assertEquals("note", JSONObject(api.orders[0].second).getString("text"))
        assertTrue(JSONObject(api.orders[1].second).getBoolean("keep"))
        assertFalse(Feature.RECORDER_MARK.shipped)
        assertFalse(Feature.BLACKBOX_KEEP.shipped)
    }

    @Test
    fun `the list of files asks for its period and stream`() {
        controller.refreshFiles(1, "audio")
        assertTrue(api.reads.contains("/api/recorder/list?from_ms=32400000&to_ms=36000000&stream=audio"))
        assertNull(controller.segments!!.items.single().endMs)
        assertEquals(9L, controller.segments!!.next)
        assertEquals("x", controller.marks.single().text)
    }

    @Test
    fun `a capture that says nothing is taken as simulated`() {
        val box = blackBoxOf(JSONObject(BOX))!!
        assertTrue(box.captures.single().simulated)
        assertEquals(2L, box.writeErrors)
    }

    @Test
    fun `an empty or long mark is not sent`() {
        assertNull(markBody("  ", 1))
        assertNull(markBody("a".repeat(MARK_MAX + 1), 1))
    }

    @Test
    fun `roles and the plan of RDS2 are read`() {
        val roles = rolesOf(JSONObject("""{"actions":["read","arm"],"changed":[],"roles":[{"role":"viewer","permissions":["read"],"users":[{"actor":"a","disabled":true}]}]}"""))!!
        assertTrue(roles.roles.single().users.single().disabled)
        assertNull(rds2Of(JSONObject("{}")))
        val plan = rds2Of(JSONObject("""{"settings":{"rds2":{"on":true,"levels_khz":[1,0,0]}},"rds2":{"simulated":true,"applied":false,
"capability":"rds2.apply","total_khz":3,"order":"rds2.on=1\n","carriers":[{"number":1,"khz":66.5,"level_khz":1}]}}"""))!!
        assertTrue(plan.on)
        assertEquals(listOf("rds2.on=1"), plan.order)
        assertEquals(66.5, plan.carriers.single().khz, 0.0)
    }
}
