// =============================================================================
// SYNWAVE - ExtrasTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Tests of traffic announcements, data sources, the chain on air, the RF verdicts and the multiplex output: what is read
// and what is sent.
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

private const val SOURCES = """{"revision":4,"types":["http"],"sources":[
{"id":"a","name":"Web","type":"http","enabled":true,"url":"http://x","password":"","has_password":true,"status":"fresh","error":null,"age_s":3,
"shown":{"raw":"r","ps":"SYN","radiotext":"Song"}},
{"id":"b","name":"File","type":"file","enabled":false,"status":"off","error":null,"age_s":null,"shown":null}]}"""

private const val TRAFFIC = """{"settings":{"ps":"SYNWAVE","tp":true,"other_stations":[{"pi":"E201","ps":"OTHER","tp":true},{"pi":"E202","ps":"NO","tp":false}]},
"announcements":[{"station":null,"actor":"ana","until":"12:00"}]}"""

private const val MULTIPLEX = """{"enabled":true,"switches":SWITCHES,"report":{"channel":"12A","encoder":"e","output":true,
"setup":{"name":"Day","modified":true},"setups":[{"name":"Night","stations":2,"used_cu":300}],"stations":[],"alarms":[]}}"""

private class ExtrasFake : StationApi(Http { _, _ -> null }) {
    var switches = "{}"
    val orders = mutableListOf<Pair<String, String>>()

    override fun read(target: Target, bearer: String, route: String): Answered<Envelope> {
        val data = when (route) {
            "/api/v1/me" -> """{"actor":"e","role":"engineer","permissions":["read","configure","programme"]}"""
            "/api/v1/rds" -> TRAFFIC
            "/api/rds/sources" -> SOURCES
            "/api/stations" -> MULTIPLEX.replace("SWITCHES", switches)
            else -> "{}"
        }
        return Answered.Ok(Envelope(JSONObject(data), "boot"))
    }

    override fun station(target: Target, bearer: String, route: String, body: String): Answered<Envelope> {
        orders.add(route to body)
        return Answered.Ok(Envelope(JSONObject("{}"), "boot"))
    }

    override fun send(target: Target, bearer: String, actor: String, command: Command): Answered<Envelope> {
        orders.add(command.route to command.parameters.toString())
        return Answered.Ok(Envelope(JSONObject("{}"), "boot"))
    }
}

class ExtrasTest {
    private val api = ExtrasFake()
    private val access = Access(Target("https://192.168.1.2:443"), "t", true)

    private fun editors(): EditorsController {
        val editors = EditorsController(api) { it.run() }
        editors.use(access)
        editors.refreshRds()
        return editors
    }

    private fun station(): StationController {
        val controller = StationController(api, { it.run() }, { 0L }, {})
        controller.use(access)
        controller.refresh(Data.STATIONS)
        return controller
    }

    @Test
    fun onlyStationsWithTrafficProgrammesCanAnnounce() {
        val traffic = trafficOf(JSONObject(TRAFFIC))!!
        assertEquals(listOf(null, "E201"), traffic.carriers.map { it.pi })
        assertNull(traffic.running.single().station)
        assertNull(trafficOf(JSONObject("""{"settings":{"tp":true}}""")))
    }

    @Test
    fun anAnnouncementIsOrderedOnlyWithinItsLimits() {
        val editors = editors()
        editors.startTraffic("E201", 5)
        editors.stopTraffic(null)
        assertEquals(2, api.orders.size)
        val started = JSONObject(api.orders[0].second)
        assertEquals("/api/v1/rds/traffic", api.orders[0].first)
        assertTrue(started.getBoolean("on"))
        assertEquals(5, started.getInt("minutes"))
        assertEquals("E201", started.getString("station"))
        assertFalse(JSONObject(api.orders[1].second).has("station"))
        editors.startTraffic("E202", 5)
        editors.startTraffic(null, TRAFFIC_MINUTES_MAX + 1)
        editors.stopTraffic("E201")
        assertEquals(2, api.orders.size)
    }

    @Test
    fun aSourceIsSwitchedWithoutItsStateOrItsPassword() {
        editors().switchSource("b", true)
        val body = JSONObject(api.orders.single().second)
        assertEquals(4L, body.getLong("base_revision"))
        val sources = body.getJSONArray("sources")
        assertEquals(2, sources.length())
        for (index in 0 until sources.length()) {
            val one = sources.getJSONObject(index)
            assertEquals("", one.getString("password"))
            listOf("has_password", "status", "error", "age_s", "shown").forEach { assertFalse(it, one.has(it)) }
        }
        assertTrue(sources.getJSONObject(1).getBoolean("enabled"))
        assertNull(rdsSourcesOf(JSONObject(SOURCES))!!.switched("z", true))
    }

    @Test
    fun theChainGivesFiguresOnlyWithAGoodLink() {
        val mpx = """"mpx":{"deviation_peak_hz":70000,"rds":{"ps":"SYN"}}"""
        val good = onAirChainOf(JSONObject("""{"enabled":true,"link":"ok","origin":"SIMULATED",$mpx}"""))
        assertEquals(70000.0, good.peakHz!!, 0.0)
        assertTrue(good.simulated)
        assertEquals("SYN", good.ps)
        val old = onAirChainOf(JSONObject("""{"enabled":true,"link":"stale",$mpx}"""))
        assertNull(old.peakHz)
        assertEquals("", old.ps)
    }

    @Test
    fun aVerdictThatWasNotGivenStaysUnknown() {
        assertNull(maskVerdictOf(JSONObject("""{"mask":{"limits":"other_cases","exceeded":null}}"""))!!.exceeded)
        assertNull(maskVerdictOf(JSONObject("{}")))
        val check = limitChecksOf(JSONObject("""{"checks":[{"id":"mer","unit":"dB","state":"ok","value":21.25}]}""")).single()
        assertEquals("ok" to "21.3", check.state to check.value)
        assertNull(fmHistoryOf(JSONObject("""{"fm_history":{"enabled":false}}""")))
        assertNull(campaignsOf(JSONObject("""{"campaigns":{"enabled":false}}""")))
    }

    @Test
    fun theOutputAndTheSavedMultiplexesAreOrderedAsTheServerTakesThem() {
        val station = station()
        station.saveOutput(false)
        station.loadMultiplex("Night")
        station.loadMultiplex("Other")
        assertEquals(listOf("/api/stations/output", "/api/stations/setups"), api.orders.map { it.first })
        assertFalse(JSONObject(api.orders[0].second).getBoolean("running"))
        val loaded = JSONObject(api.orders[1].second)
        assertEquals("load" to "Night", loaded.getString("action") to loaded.getString("name"))
    }

    @Test
    fun theServerSwitchesHoldBackStartingAndLoadingButNeverStopping() {
        api.switches = """{"output":false,"setups":false}"""
        val station = station()
        station.saveOutput(true)
        station.loadMultiplex("Night")
        assertTrue(api.orders.isEmpty())
        station.saveOutput(false)
        assertEquals("/api/stations/output", api.orders.single().first)
    }
}
