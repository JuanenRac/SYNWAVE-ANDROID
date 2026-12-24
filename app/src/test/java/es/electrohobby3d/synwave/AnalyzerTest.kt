// =============================================================================
// SYNWAVE - AnalyzerTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The documents of the analyzer as the server passes them on. Every figure here is made up for the test.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import es.electrohobby3d.synwave.network.Target
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

private const val SUMMARY = """{"enabled":true,"link":"ok","reading":{"state":"ok","stale":false,"simulated":true,
    "tuning":{"tunable":true,"frequency_hz":100000000,"sample_rate_hz":1024000,"gain_db":20},
    "signals":[{"frequency_hz":100000000,"peak_dbfs":-12.5,"snr_estimate_db":31.0,"band":"FM","dab_block":null},{"offset_hz":5}]}}"""
private const val SPECTRUM = """{"reading":{"simulated":true,"spectrum":{"center_hz":100000000,"first_offset_hz":-500,"bin_hz":100,
    "levels":[-90,-80,-70,-60,-50,-10,-50,-60,-70,-80],"max_hold":[],"average":[],"bands":[{"name":"FM","start_hz":99999500,"stop_hz":100000500}]}}}"""
private const val ROWS = """{"reading":{"rows":[{"levels":[-90,-80]},{"levels":[-70,-60]}]}}"""

private class Served : StationApi(Http(SchemeMemory({ emptySet() }, {})) { _, _ -> null }) {
    val asked = mutableListOf<String>()
    var link = "ok"
    var order: Answered<Envelope> = Answered.Ok(Envelope(JSONObject(), ""))

    override fun read(target: Target, bearer: String, route: String): Answered<Envelope> {
        asked.add(route)
        val body = when {
            route.startsWith("/api/v1/analyzer/waterfall") -> ROWS
            route == "/api/v1/analyzer/spectrum" -> SPECTRUM
            else -> if (link == "ok") SUMMARY else """{"enabled":true,"link":"$link","reading":null}"""
        }
        return Answered.Ok(Envelope(JSONObject(body), "boot"))
    }

    override fun tune(target: Target, bearer: String, body: String): Answered<Envelope> {
        asked.add("tune $body")
        return order
    }
}

class AnalyzerTest {
    private val access = Access(Target("https://192.0.2.10:8471"), "token", true)

    @Test
    fun theSummaryKeepsTheMarkOfSimulatedDataAndOnlyWholeSignals() {
        val summary = analyzerOf(JSONObject(SUMMARY))
        assertEquals(true, summary.simulated)
        assertEquals(100_000_000L, summary.tuning?.frequencyHz)
        assertEquals(listOf(Signal(100_000_000, -12.5, 31.0, "FM")), summary.signals)
    }

    @Test
    fun aMarkerReadsTheStrongestLevelNearItAndNothingOutsideTheReceiver() {
        val spectrum = spectrumOf(JSONObject(SPECTRUM))!!
        assertEquals(99_999_500.0, spectrum.firstHz, 0.1)
        assertEquals(-10.0, spectrum.levelAt(100_000_000)!!, 0.001)
        assertNull(spectrum.levelAt(101_000_000))
    }

    @Test
    fun theNewestRowOfTheWaterfallComesFirst() {
        assertEquals(listOf(-70.0, -60.0), waterfallOf(JSONObject(ROWS)).first())
    }

    @Test
    fun whatIsTypedIsKeptWithinWhatTheReceiverTakes() {
        assertEquals(100_500_000L, parseMegahertz(" 100,5 "))
        assertNull(parseMegahertz("12"))
        assertNull(parseMegahertz("2400"))
        assertNull(parseGain("80"))
        assertEquals(12.5, parseGain("12,5")!!, 0.001)
    }

    @Test
    fun aLinkThatIsDownLeavesNoSpectrumOnTheScreen() {
        val api = Served()
        val analyzer = AnalyzerController(api, Executor { it.run() })
        analyzer.use(access)
        analyzer.refresh()
        assertEquals(10, analyzer.spectrum?.levels?.size)
        api.link = "unreachable"
        analyzer.refresh()
        assertNull(analyzer.spectrum)
        assertTrue(analyzer.waterfall.isEmpty())
    }

    @Test
    fun tuningNeedsASessionAndSaysWhenItIsRefused() {
        val api = Served()
        val analyzer = AnalyzerController(api, Executor { it.run() })
        analyzer.use(access.copy(signedIn = false))
        analyzer.tune(100_000_000, null)
        assertTrue(api.asked.isEmpty())
        analyzer.use(access)
        api.order = Answered.Forbidden
        analyzer.tune(100_000_000, 20.0)
        assertEquals(Notice.FORBIDDEN, analyzer.notice)
        assertTrue(api.asked.single().startsWith("tune {"))
    }
}
