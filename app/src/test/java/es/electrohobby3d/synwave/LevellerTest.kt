// =============================================================================
// SYNWAVE - LevellerTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Tests of the loudness leveller: what is read, what is offered and what is sent.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import es.electrohobby3d.synwave.network.Target
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private fun levellerAnswer(switches: String, general: String) = """{"enabled":true,"switches":$switches,"report":{"channel":"12A",
"encoder":"enc","ensemble":{"id":"E1C0","label":"SYNWAVE"},$general
"stations":[{"id":3,"name":"Three","on_air":"main","leveller":"loudnorm","leveller_in_use":"synwave","alarms":[]},
{"id":4,"name":"Four","on_air":"main","alarms":[]}],
"alarms":[{"code":"LEVELLER_FALLBACK","severity":"warning","station":3}]}}"""

private const val GENERAL = """"leveller":"","levellers":{"synwave":true,"loudnorm":false},"""

private class LevellerFake : StationApi(Http { _, _ -> null }) {
    var switches = "{}"
    var general = GENERAL
    val orders = mutableListOf<Pair<String, String>>()

    override fun read(target: Target, bearer: String, route: String): Answered<Envelope> {
        val data = when (route) {
            "/api/v1/me" -> """{"actor":"e","role":"engineer","permissions":["read","configure"]}"""
            "/api/stations" -> levellerAnswer(switches, general)
            else -> "{}"
        }
        return Answered.Ok(Envelope(JSONObject(data), "boot"))
    }

    override fun station(target: Target, bearer: String, route: String, body: String): Answered<Envelope> {
        orders.add(route to body)
        return Answered.Ok(Envelope(JSONObject("{}"), "boot"))
    }
}

class LevellerTest {
    private val api = LevellerFake()

    private fun controller(vararg on: Feature): StationController {
        val controller = StationController(api, { it.run() }, { 0L }, {})
        controller.allows = { it in on }
        controller.use(Access(Target("https://192.168.1.2:443"), "t", true))
        controller.refresh(Data.STATIONS)
        return controller
    }

    @Test
    fun theLevellersAreReadAsTheServiceSaysThem() {
        val report = stationsOf(JSONObject(levellerAnswer("{}", GENERAL))).report!!
        assertEquals(Levellers("", setOf("loudnorm")), report.levellers)
        assertEquals("loudnorm" to "synwave", report.stations[0].leveller to report.stations[0].levellerInUse)
        assertEquals("" to "", report.stations[1].leveller to report.stations[1].levellerInUse)
        // One that cannot run is offered only where it is already asked for.
        assertEquals(listOf("synwave"), report.levellers!!.choices(""))
        assertEquals(listOf("synwave", "loudnorm"), report.levellers!!.choices("loudnorm"))
        assertNull(stationsOf(JSONObject(levellerAnswer("{}", ""))).report!!.levellers)
    }

    @Test
    fun theOrdersCarryWhatTheServerTakes() {
        val controller = controller(Feature.STATION_LEVELLER)
        controller.saveLeveller(null, "synwave")
        controller.saveLeveller(3, "")
        assertEquals("/api/stations/leveller" to """{"leveller":"synwave"}""", api.orders[0])
        assertEquals("/api/stations/3" to """{"leveller":""}""", api.orders[1])
        // One that does not exist, and a station that is not there.
        controller.saveLeveller(3, "other")
        controller.saveLeveller(9, "synwave")
        assertEquals(2, api.orders.size)
    }

    @Test
    fun nothingIsSentWithTheSwitchOffOrWithTheFunctionOffOnTheServer() {
        controller().saveLeveller(null, "synwave")
        api.switches = """{"edit":false}"""
        controller(Feature.STATION_LEVELLER).saveLeveller(3, "synwave")
        api.switches = "{}"
        api.general = ""
        controller(Feature.STATION_LEVELLER).saveLeveller(null, "synwave")
        assertTrue(api.orders.isEmpty())
    }

    @Test
    fun theAlarmHasItsWordsInEveryLanguage() {
        val folders = File("src/main/res").listFiles { file -> file.name.startsWith("values") && File(file, "strings_console.xml").exists() }!!
        assertEquals(8, folders.size)
        folders.forEach { assertTrue(it.name, """name="sta_leveller"""" in File(it, "strings_console.xml").readText()) }
        assertTrue("\"LEVELLER_FALLBACK\"" in File("src/main/java/es/electrohobby3d/synwave/StationsScreen.kt").readText())
    }
}
