// =============================================================================
// SYNWAVE - LiveTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Tests of the live readings: what is shown as not available, what is marked as simulated and what is asked.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CATALOG = """{"groups":{"pa":{"en":"Power amplifier","es":"Amplificador"}},
"quantities":[{"id":"pa.forward_power","group":"pa","type":"number","names":{"en":"Forward power","es":"Potencia directa"}},
{"id":"pa.vswr","group":"pa","type":"number","names":{"en":"VSWR"}}]}"""

class LiveTest {
    @Test
    fun aReadingWithoutAValueIsNotFilledIn() {
        val readings = readingsOf(
            JSONObject(
                """{"readings":[
                {"metric_id":"pa.forward_power","value":300.5,"unit":"W","quality":"VALID","origin":"SIMULATED"},
                {"metric_id":"pa.vswr","value":null,"unit":"ratio","quality":"UNAVAILABLE","origin":"HARDWARE"},
                {"metric_id":"fans.speed","instance":"2","value":0,"unit":"rpm","quality":"SENSOR_FAULT"}]}""",
            ),
        )
        assertEquals(listOf("300.5", null, null), readings.map { it.value })
        assertEquals(listOf(true, false, true), readings.map { it.simulated })
        assertEquals("2", readings[2].instance)
        assertEquals("STALE", shownQuality("VALID", fresh = false))
        assertEquals("UNAVAILABLE", shownQuality("UNAVAILABLE", fresh = false))
    }

    @Test
    fun theCatalogNamesAndGroupsTheReadings() {
        val catalog = catalogOf(JSONObject(CATALOG))
        assertEquals("Potencia directa", catalog.name("pa.forward_power", "es"))
        assertEquals("VSWR", catalog.name("pa.vswr", "es"))
        assertEquals("other.id", catalog.name("other.id", "es"))
        assertEquals("Amplificador", catalog.groupName("pa", "es"))
        val readings = listOf("other.id", "pa.vswr", "pa.forward_power").map { Reading(it, null, null, "", "VALID", true) }
        val groups = grouped(readings, catalog)
        assertEquals(listOf("pa", null), groups.map { it.first })
        assertEquals(listOf("pa.forward_power", "pa.vswr"), groups[0].second.map { it.metric })
    }

    @Test
    fun anUnusableSnapshotShowsNoFigure() {
        val text = """{"channels":[{"channel":1,"quality":"%s","origin":"SIMULATED","frequency_hz":100000000,"on_air":false,
            "mpx":{"deviation_peak_hz":68000},"rds":{"enabled":true,"ps":"EXAMPLE","ct":null}}]}"""
        val good = fmChannelsOf(JSONObject(text.format("VALID"))).single()
        assertEquals(100_000_000L, good.frequencyHz)
        assertEquals("68000", good.deviationPeakHz)
        assertEquals("EXAMPLE", good.ps)
        assertNull(good.pi)
        assertTrue(good.simulated)
        val bad = fmChannelsOf(JSONObject(text.format("UNAVAILABLE"))).single()
        assertNull(bad.frequencyHz)
        assertNull(bad.onAir)
        assertNull(bad.ps)
        assertEquals("100 MHz", megahertz(100_000_000))
        assertEquals("174.928 MHz", megahertz(174_928_000))
    }

    @Test
    fun dabOutputsThatAreOffHaveNoCounts() {
        val dab = dabChannelsOf(
            JSONObject(
                """{"channels":[{"channel":1,"quality":"VALID","origin":"SIMULATED","block":"12C",
                "ensemble":{"eid":"4FFF","label":"Simulated"},"capacity":{"total_cu":864,"used_cu":168},
                "subchannels":[{"id":1,"bitrate_kbps":96}],
                "services":[{"label":"One","subchannel_ids":[1],"audio":{"level_left_dbfs":-14.5,"level_right_dbfs":null}}],
                "eti":{"active":false,"frames":null},"edi":{"active":true,"packets":12,"destination":"192.168.1.9:12000"}}]}""",
            ),
        ).single()
        assertFalse(dab.etiActive!!)
        assertNull(dab.etiFrames)
        assertEquals("12", dab.ediPackets)
        assertNull(dab.ediLostPackets)
        assertNull(dab.tistPresent)
        assertEquals(DabService("One", "96", "-14.5", null, "chain:1:1"), dab.services.single())
    }
}
