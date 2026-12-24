// =============================================================================
// SYNWAVE - RecordsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.CheckResult
import es.electrohobby3d.synwave.model.historyOf
import es.electrohobby3d.synwave.model.nodesOf
import es.electrohobby3d.synwave.model.preflightOf
import es.electrohobby3d.synwave.model.reportOf
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsTest {
    @Test
    fun aHistoryWithoutAKnownOriginIsSimulatedAndKeepsItsHoles() {
        val series = historyOf(
            JSONObject("""{"metric_id":"pa.forward_power","unit":"W","points":[{"t":"a","value":1.5,"min":1,"max":2},{"t":"b","value":null,"min":null,"max":null}]}"""),
        )
        assertTrue(series.simulated)
        assertEquals(1.0, series.low!!, 0.0)
        assertEquals(2.0, series.high!!, 0.0)
        assertNull(series.points[1].value)
        assertNull(series.instance)
    }

    @Test
    fun aMonthWithoutReadingsSaysNothingKnown() {
        val report = reportOf(JSONObject("""{"month":"2030-01","complete":false,"simulated":true,"readings":{"recorded_hours":0,"on_air_hours":null,"interruptions":null},"alarms":{"raised":2,"unacknowledged":1}}"""))
        assertNull(report.onAirHours)
        assertNull(report.interruptions)
        assertEquals(2, report.alarms)
    }

    @Test
    fun aCheckThisVersionDoesNotKnowIsNotAPass() {
        val found = preflightOf(JSONObject("""{"ready":false,"checks":[{"id":"X","group":"server","result":"MAYBE"}]}"""))
        assertEquals(CheckResult.UNKNOWN, found.checks.single().result)
        assertTrue(found.simulated)
    }

    @Test
    fun nodesSayWhenTheyWereLastHeard() {
        val found = nodesOf(JSONObject("""{"simulated":true,"nodes":[{"node_id":"a","kind":"pa","status":"online","enrolled":true,"firmware":null,"last_seen_age_ms":4200}]}"""))
        assertEquals(4L, found.nodes.single().seenSecondsAgo)
        assertNull(found.nodes.single().firmware)
    }
}
