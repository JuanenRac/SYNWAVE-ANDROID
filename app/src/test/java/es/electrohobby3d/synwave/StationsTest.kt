// =============================================================================
// SYNWAVE - StationsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Tests of the streaming stations: what is read, what is not filled in, and hearing one station.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val REPORT = """{"enabled":true,"report":{"channel":"12A","encoder":"enc","ensemble":{"id":"E1C0","label":"SYNWAVE"},
"capacity":{"used":72,"total":864},"chain":{"state":"running","frames":10},
"alarms":[{"code":"BACKUP","severity":"warning","station":1},{"code":"CHAIN","severity":"critical","station":null}],
"stations":[{"id":1,"name":"One","label":"ONE","sid":"A001","bitrate_kbps":96,"on_air":"backup","title":"Song","label_on_air":"Song",
"levels":{"peak_l":-6.5,"peak_r":null,"rms_l":-20,"rms_r":null},"alarms":[{"code":"BACKUP","severity":"warning"}]},
{"id":2,"name":"Two","on_air":"off","title":"","label_on_air":"","levels":null,"alarms":[]}]}}"""

private class StationsFake : StationApi(Http { _, _ -> null }) {
    var stations: Answered<Envelope> = Answered.Ok(Envelope(JSONObject(REPORT), "boot"))
    var sent = 0

    override fun read(target: Target, bearer: String, route: String): Answered<Envelope> = when (route) {
        "/api/stations" -> stations
        "/api/v1/me" -> Answered.Ok(Envelope(JSONObject("""{"actor":"v","role":"viewer","permissions":["read"]}"""), "boot"))
        else -> Answered.Ok(Envelope(JSONObject("{}"), "boot"))
    }

    override fun send(target: Target, bearer: String, actor: String, command: Command): Answered<Envelope> {
        sent++
        return Answered.Ok(Envelope(JSONObject("{}"), "boot"))
    }
}

private class FakePlayer : StationPlayer {
    val started = mutableListOf<Int>()
    var stops = 0
    var ended: ((Boolean) -> Unit)? = null

    override fun start(target: Target, bearer: String, station: Int, ended: (failed: Boolean) -> Unit) {
        started.add(station)
        this.ended = ended
    }

    override fun stop() {
        stops++
    }
}

class StationsTest {
    private var now = 0L
    private val api = StationsFake()
    private val player = FakePlayer()

    private fun controller(): StationController {
        val controller = StationController(api, { it.run() }, { now }, {}, player)
        controller.use(Access(Target("https://192.168.1.2:443"), "t", false))
        controller.refresh(Data.STATIONS)
        return controller
    }

    @Test
    fun aMissingLevelIsNotFilledIn() {
        val report = stationsOf(JSONObject(REPORT)).report!!
        val one = report.stations[0]
        assertEquals("backup", one.source)
        assertEquals("Song", one.dls)
        assertEquals(-6.5, one.levels!!.peakLeft!!, 0.0)
        assertNull(one.levels.peakRight)
        assertNull(report.stations[1].levels)
        assertEquals(listOf(1, null), report.alarms.map { it.station })
        assertEquals("72", report.capacityUsed)
        assertEquals(0f, meterFill(null), 0f)
        assertEquals(0f, meterFill(-90.0), 0f)
        assertEquals(0.5f, meterFill(-30.0), 0.001f)
        assertEquals(1f, meterFill(3.0), 0f)
    }

    @Test
    fun aMeterDrawsOnlyARecentLevel() {
        val stations = stationsOf(JSONObject(REPORT)).report!!.stations
        assertEquals(-6.5, shownLevels(stations[0], fresh = true)!!.peakLeft!!, 0.0)
        assertNull(shownLevels(stations[0], fresh = false))
        assertNull(shownLevels(stations[1], fresh = true))
    }

    @Test
    fun theBarRisesAtOnceAndTheHeldPeakWaitsBeforeItFalls() {
        val meter = Ballistics()
        repeat(4) { meter.step(-10.0, -18.0, 33) }
        assertTrue(meter.present && meter.peak > -12f && meter.average < meter.peak)
        assertEquals(meter.peak, meter.hold, 0f)
        val top = meter.hold
        repeat(10) { meter.step(-40.0, -45.0, 100) }
        assertEquals(-30f, meter.peak, 0.5f)
        assertEquals(top, meter.hold, 0f)
        repeat(40) { meter.step(-40.0, -45.0, 100) }
        assertEquals(-40f, meter.hold, 0f)
        assertTrue(meter.still)
        meter.step(null, null, 33)
        assertFalse(meter.present)
        assertEquals(0, segmentsOf(meter.peak))
        assertEquals(METER_SEGMENTS, segmentsOf(0f))
        assertEquals(METER_SEGMENTS / 2, segmentsOf(-30f))
    }

    @Test
    fun thePageOnlyReadsAndTellsWhatItCannot() {
        val controller = controller()
        assertEquals(2, controller.stations!!.report!!.stations.size)
        assertTrue(controller.stationsFresh())
        api.stations = Answered.Refused("BUSY, stations_not_answering")
        controller.refresh(Data.STATIONS)
        assertTrue(controller.stationsSilent)
        assertFalse(controller.stationsFresh())
        api.stations = Answered.Refused("NOT_FOUND")
        controller.refresh(Data.STATIONS)
        assertTrue(controller.stationsMissing)
        assertEquals(0, api.sent)
    }

    @Test
    fun oneStationIsHeardAndAnotherServerEndsIt() {
        val controller = controller()
        controller.listen(1)
        assertEquals(1, controller.listening)
        val first = player.ended!!
        controller.listen(2)
        first(true)
        assertEquals(2, controller.listening)
        assertFalse(controller.listenFailed)
        controller.listen(2)
        assertNull(controller.listening)
        controller.listen(1)
        player.ended!!(true)
        assertNull(controller.listening)
        assertTrue(controller.listenFailed)
        controller.listen(1)
        val before = player.stops
        controller.use(null)
        assertNull(controller.listening)
        assertTrue(player.stops > before)
        assertEquals(listOf(1, 2, 1, 1), player.started)
    }

    @Test
    fun thePiecesOfAudioAreCutIntoWholeFrames() {
        val cutter = FrameCutter()
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), cutter.cut(byteArrayOf(1, 2, 3, 4, 5, 6)))
        assertArrayEquals(ByteArray(0), cutter.cut(byteArrayOf(7)))
        assertArrayEquals(byteArrayOf(5, 6, 7, 8), cutter.cut(byteArrayOf(8, 9), 1))
    }

    @Test
    fun theStopButtonStaysOnTheStationsPage() {
        assertTrue(Page.STATIONS in STATION_PAGES)
    }
}
