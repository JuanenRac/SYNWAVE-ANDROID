// =============================================================================
// SYNWAVE - StationTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Tests of the pages of the station: plain http rules, what the server says, what is sent and who may send it.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val PIN = "ab".repeat(32)

private class FakeApi(var role: String = "operator", var permissions: String = """["read","acknowledge","inhibit","programme"]""") :
    StationApi(Http { _, _ -> null }) {
    val sent = mutableListOf<Command>()
    var restarts = 0
    var alarmList = "[]"
    var check: Answered<Envelope>? = null
    val asked = mutableListOf<String>()

    override fun read(target: Target, bearer: String, route: String): Answered<Envelope> {
        asked.add(route)
        if (route == "/api/v1/audit/verify") check?.let { return it }
        val data = when (route) {
            "/api/v1/me" -> """{"actor":"maria","role":"$role","permissions":$permissions}"""
            "/api/v1/system" -> """{"health":"ONLINE","config_generation":4,"simulated":true,"transmitter":{"state":"STOPPED","rf_condition":"MUTED"}}"""
            "/api/v1/alarms" -> """{"alarms":$alarmList}"""
            else -> "{}"
        }
        return Answered.Ok(Envelope(JSONObject(data), "boot"))
    }

    override fun send(target: Target, bearer: String, actor: String, command: Command): Answered<Envelope> {
        sent.add(command)
        return Answered.Ok(Envelope(JSONObject("{}"), "boot"))
    }

    override fun restart(target: Target, bearer: String): Answered<Envelope> {
        restarts++
        return Answered.Ok(Envelope(JSONObject("{}"), "boot"))
    }
}

class StationTest {
    private var now = 0L
    private val alarm = Alarm("a1", "X", "CRITICAL", "2030-01-01T00:00:00Z", active = true, latched = true, acknowledgedBy = null)

    private fun controller(api: FakeApi, signedIn: Boolean = true): StationController {
        val controller = StationController(api, { it.run() }, { now }, {})
        controller.use(Access(Target("https://192.168.1.2:443"), "t", signedIn))
        controller.refresh(Data.STATION)
        return controller
    }

    @Test
    fun theStatusPageReadsTheLiveReadingsAndSendsNothing() {
        val api = FakeApi()
        val controller = controller(api)
        controller.refresh(Data.STATION)
        listOf("/api/v1/telemetry", "/api/v1/telemetry/fm", "/api/v1/telemetry/dab", "/api/v1/alarms").forEach { assertTrue(it, it in api.asked) }
        assertEquals(1, api.asked.count { it == "/api/v1/telemetry/catalog" })
        assertTrue(api.sent.isEmpty())
        assertTrue(controller.readingsFresh())
        now += STALE_AFTER_MS + 1
        assertFalse(controller.readingsFresh())
        assertFalse(controller.fmFresh())
    }

    @Test
    fun theMarkOfSimulatedDataFollowsWhatIsRead() {
        val api = FakeApi()
        val analyzer = AnalyzerController(api, { it.run() })
        val records = RecordsController(api, { it.run() })
        val editors = EditorsController(api, { it.run() })
        val console = ConsoleController(api, { it.run() })
        val equipment = EquipmentController(api, { it.run() })
        val mux = MuxController(api, { it.run() })
        val empty = StationController(api, { it.run() }, { now }, {})
        assertFalse(simulatedShown(empty, analyzer, records, editors, console, equipment, mux))
        assertTrue(simulatedShown(controller(api), analyzer, records, editors, console, equipment, mux))
    }

    @Test
    fun plainHttpOnlyToPrivateAddresses() {
        listOf("10.0.0.1", "172.16.0.1", "172.31.255.1", "192.168.0.180", "127.0.0.1", "localhost").forEach { assertTrue(it, isPrivateLanHost(it)) }
        listOf("8.8.8.8", "172.32.0.1", "192.169.0.1", "010.0.0.1", "10.example.com", "synwave.local", "").forEach { assertFalse(it, isPrivateLanHost(it)) }
        assertEquals(Address("192.168.0.5", HTTP_PORT, false), parseAddress("http://192.168.0.5"))
        assertEquals("http://10.0.0.2:8470/api/health", parseAddress("http://10.0.0.2:8470")!!.url("/api/health"))
        assertNull(parseAddress("http://example.com"))
        assertTrue(parseAddress("192.168.0.5")!!.secure)
    }

    @Test
    fun aFingerprintLeavesOutPlainHttp() {
        val settings = ServerSettings("http://192.168.0.5", "http://192.168.4.1")
        assertEquals(listOf(Path.ETHERNET, Path.SCREEN_WIFI), endpoints(settings).map { it.path })
        assertTrue(endpoints(settings.copy(fingerprint = PIN)).isEmpty())
    }

    @Test
    fun aHostReachedOverHttpsIsNeverSentPlainHttp() {
        var known = emptySet<String>()
        val memory = SchemeMemory({ known }, { known = it })
        memory.sawHttps("192.168.0.5")
        val http = Http(memory) { _, _ -> null }
        assertEquals(Reply.None(Lost.DOWNGRADE), http.send(Target("http://192.168.0.5:80"), "GET", "/api/health"))
        assertEquals(Reply.None(Lost.NO_NETWORK), http.send(Target("http://192.168.0.6:80"), "GET", "/api/health"))
        assertEquals(Reply.None(Lost.CERTIFICATE), http.send(Target("http://8.8.8.8:80"), "GET", "/api/health"))
        assertEquals(Attempt.Failed(Failure.DOWNGRADE), probe(Endpoint(Path.ETHERNET, Address("192.168.0.5", 80, false), null), memory = memory) { _, _ -> null })
        memory.forget(setOf("192.168.0.5"))
        assertFalse(memory.refusesPlain("192.168.0.5"))
    }

    @Test
    fun anAuditorAsksOnlyForTheAudit() {
        val api = FakeApi(AUDITOR, """["audit"]""")
        val controller = controller(api)
        assertTrue(controller.auditOnly)
        controller.refresh(Data.SYSTEM)
        controller.watchAlarms()
        assertEquals(listOf("/api/v1/me", "/api/v1/audit/events", "/api/v1/audit/verify"), api.asked)
        api.check = Answered.Ok(Envelope(JSONObject("""{"intact":false,"entries":4,"unsealed":1,"broken_at":2}"""), "boot"))
        controller.refresh(Data.SYSTEM)
        assertEquals(AuditCheck(intact = false, entries = 4, unsealed = 1, brokenAt = 2), controller.auditCheck)
        api.check = Answered.Refused("NOT_FOUND")
        controller.refresh(Data.SYSTEM)
        assertNull(controller.auditCheck)
        assertTrue(controller.auditUnchecked)
        assertNull(controller.notice)
    }

    @Test
    fun aCheckThatSaysNothingIsNotIntact() {
        assertEquals(AuditCheck(intact = false, entries = 0, unsealed = 0, brokenAt = null), auditCheckOf(JSONObject("{}")))
        assertTrue("SIGNAL_READY" in TX_CONDITIONS)
    }

    @Test
    fun theTransmitterAsTheServerSaysIt() {
        val state = stationOf(
            JSONObject(
                """{"health":"ONLINE","config_generation":2,"transmitter":{"state":"STOPPED","rf_condition":"ACTIVE",
                "blockers":["ARMED"],"mute_request":{"status":"CONFIRMED"},"local_only":{"locked":false,"readable":false}}}""",
            ),
        )
        // A confirmation is not repeated against the RF condition, and a lock that cannot be read is not "off".
        assertEquals(Mute.UNCONFIRMED, state.mute)
        assertEquals("UNREADABLE", state.localOnly)
        assertEquals(listOf("ARMED"), state.blockers)
        assertNull(state.reference)
    }

    @Test
    fun anEditSendsBackTheRestOfTheTimetable() {
        val table = timetableOf(
            JSONObject(
                """{"revision":7,"timetable":{"time_zone":"UTC","defaults":{"service_label":"One"},
                "weekly":[{"id":"a","name":"A","days":[1],"start":"08:00","end":"09:00","changes":{}}],"events":[]}}""",
            ),
        )
        val added = table.with(Entry(WEEKLY, "b", "B", listOf(2, 1), "10:00", "24:00", Fields(mapOf("dls" to "x"), listOf("news"))))
        assertEquals(2, added.getJSONArray("weekly").length())
        assertEquals("[1,2]", added.getJSONArray("weekly").getJSONObject(1).getJSONArray("days").toString())
        assertEquals("One", added.getJSONObject("defaults").getString("service_label"))
        assertEquals(0, table.with(table.entries(WEEKLY).single(), remove = true).getJSONArray("weekly").length())
        assertFalse(isComplete(Entry(WEEKLY, "c", "C", emptyList(), "10:00", "11:00")))
        assertTrue(isComplete(Entry(EVENTS, "e", "E", start = "2030-06-01T20:00", end = "2030-06-01T23:00")))
    }

    @Test
    fun settingsOfTheRows() {
        val made = settingsFrom(listOf(SettingRow("a.b", SettingType.NUMBER, "3"), SettingRow("on", SettingType.BOOLEAN, "true")))
        assertNotNull(made)
        assertEquals(3, made!!.getInt("a.b"))
        assertNull(settingsFrom(listOf(SettingRow("A", SettingType.TEXT, "x"))))
        assertNull(settingsFrom(listOf(SettingRow("a", SettingType.NUMBER, "NaN"))))
        assertNull(settingsFrom(listOf(SettingRow("a", SettingType.TEXT, "1"), SettingRow("a", SettingType.TEXT, "2"))))
    }

    @Test
    fun anOrderNamesItsUserActionAndTarget() {
        val body = JSONObject(acknowledgeCommand("a1").body("maria", "id1", "2030-01-01T00:00:00Z"))
        assertEquals("alarm.acknowledge", body.getString("action"))
        assertEquals("a1", body.getString("target"))
        assertEquals("maria", body.getString("actor"))
        assertFalse(body.has("parameters"))
    }

    @Test
    fun theReasonOfARefusal() {
        val body = """{"status":"error","error":{"code":"INTERLOCK_OPEN","details":{"blockers":["DISARMED"]}}}"""
        assertEquals(Answered.Refused("INTERLOCK_OPEN, DISARMED"), answer(Reply.Got(423, body)))
        assertEquals(Answered.Expired, answer(Reply.Got(401, "")))
        assertEquals(Answered.Refused("NOT_FOUND"), answer(Reply.Got(404, "")))
    }

    @Test
    fun onlyWhatTheServerAllowsIsSent() {
        val api = FakeApi()
        val controller = controller(api)
        controller.acknowledge(alarm)
        controller.clearFault(alarm)
        controller.requestMute()
        assertEquals(listOf("alarm.acknowledge", "rf.inhibit"), api.sent.map { it.action })
        assertFalse(controller.may(CONFIGURE))
        assertFalse(controller.create(emptyList()))
    }

    @Test
    fun aClosedAlarmKeepsItsTimeAndCanStillBeAcknowledged() {
        val api = FakeApi()
        api.alarmList = """[{"alarm_id":"a2","code":"Y","severity":"ERROR","started_at":"2030-01-01T00:00:00Z",""" +
            """"updated_at":"2030-01-01T00:05:00Z","active":false,"latched":false}]"""
        val controller = controller(api)
        assertEquals("2030-01-01T00:05:00Z", controller.alarms.single().updatedAt)
        controller.acknowledge(controller.alarms.single())
        assertEquals(listOf("alarm.acknowledge"), api.sent.map { it.action })
    }

    @Test
    fun onlyNewActiveUnacknowledgedErrorsAreTold() {
        val news = NewAlarms()
        val old = alarm.copy(id = "old")
        val warning = alarm.copy(id = "w", severity = "WARNING")
        val closed = alarm.copy(id = "c", active = false)
        val taken = alarm.copy(id = "t", acknowledgedBy = "maria")
        assertTrue(news.take(false, emptyList()).isEmpty())
        assertTrue(news.take(true, listOf(old)).isEmpty())
        assertEquals(listOf("a1"), news.take(true, listOf(old, warning, closed, taken, alarm)).map { it.id })
        assertTrue(news.take(true, listOf(old, alarm)).isEmpty())
        // Another server: what it already has is not new.
        assertTrue(news.take(false, emptyList()).isEmpty())
        assertTrue(news.take(true, listOf(alarm)).isEmpty())
    }

    @Test
    fun watchingReadsTheAlarms() {
        val api = FakeApi()
        val controller = StationController(api, { it.run() }, { now }, {})
        controller.use(Access(Target("https://192.168.1.2:443"), "t", false))
        assertFalse(controller.alarmsRead)
        controller.watchAlarms()
        assertTrue(controller.alarmsRead)
        controller.use(null)
        assertFalse(controller.alarmsRead)
    }

    @Test
    fun aTokenOnlyReads() {
        val api = FakeApi()
        val controller = controller(api, signedIn = false)
        controller.requestMute()
        controller.acknowledge(alarm)
        assertTrue(api.sent.isEmpty())
        assertTrue(controller.may(READ))
        assertFalse(controller.may(INHIBIT))
    }

    @Test
    fun anOldReadingHoldsOrdersButNotTheRequestToMute() {
        val api = FakeApi()
        val controller = controller(api)
        now = STALE_AFTER_MS + 1
        controller.acknowledge(alarm)
        assertTrue(api.sent.isEmpty())
        controller.requestMute()
        assertEquals(listOf("rf.inhibit"), api.sent.map { it.action })
    }

    @Test
    fun anotherServerForgetsWhatWasRead() {
        val controller = controller(FakeApi())
        assertNotNull(controller.station)
        controller.use(Access(Target("https://192.168.1.3:443"), "t", true))
        assertNull(controller.station)
        assertNull(controller.me)
    }

    @Test
    fun theEmergencyWarningIsReadAndOnlyEnded() {
        val view = ewsOf(JSONObject("""{"enabled":true,"active":true,"until":"2030-01-01T00:30:00Z","actor":"panel","text":"WARNING","audio":false,"rds":false,"broadcast":null,"simulated":true}"""))
        assertTrue(view.active && view.simulated)
        assertFalse(view.rds || view.broadcastFailed)
        assertEquals("panel", view.actor)
        val command = endEwsCommand()
        assertEquals("ews.stop", command.action)
        assertEquals("/api/v1/ews", command.route)
        assertTrue(command.parameters!!.getBoolean("confirm"))
        val api = FakeApi()
        val controller = controller(api)
        controller.refresh(Data.ALARMS)
        assertTrue("/api/v1/ews" in api.asked)
        controller.endEws()
        assertTrue(api.sent.isEmpty())
    }
}
