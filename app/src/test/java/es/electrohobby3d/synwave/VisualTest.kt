// =============================================================================
// SYNWAVE - VisualTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.Tone
import es.electrohobby3d.synwave.model.Trail
import es.electrohobby3d.synwave.model.fractionOf
import es.electrohobby3d.synwave.model.healthTone
import es.electrohobby3d.synwave.model.rfTone
import es.electrohobby3d.synwave.model.severityTone
import es.electrohobby3d.synwave.model.sourceTone
import es.electrohobby3d.synwave.model.transmitterTone
import es.electrohobby3d.synwave.model.worstOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VisualTest {
    @Test
    fun `an unknown code is never taken for good`() {
        listOf(healthTone("UNKNOWN"), rfTone("UNKNOWN"), severityTone("?"), sourceTone("?"), healthTone("")).forEach {
            assertEquals(Tone.IDLE, it)
        }
        assertEquals(Tone.WARN, transmitterTone("SOMETHING_NEW"))
    }

    @Test
    fun `states of the station take their tone`() {
        assertEquals(Tone.GOOD, healthTone("ONLINE"))
        assertEquals(Tone.BAD, healthTone("CRITICAL"))
        assertEquals(Tone.GOOD, transmitterTone("TX_ACTIVE"))
        assertEquals(Tone.BAD, transmitterTone("FAULT_LATCHED"))
        assertEquals(Tone.IDLE, transmitterTone("STOPPED"))
        assertEquals(Tone.BAD, rfTone("FAULT-MUTED"))
        assertEquals(Tone.BAD, severityTone("critical"))
        assertEquals(Tone.WARN, sourceTone("backup"))
        assertEquals(Tone.BAD, sourceTone("silence"))
    }

    @Test
    fun `the worst state wins and none is idle`() {
        assertEquals(Tone.BAD, worstOf(listOf(Tone.GOOD, Tone.BAD, Tone.WARN)))
        assertEquals(Tone.WARN, worstOf(listOf(Tone.GOOD, Tone.WARN)))
        assertEquals(Tone.IDLE, worstOf(emptyList()))
    }

    @Test
    fun `a gauge without figures is empty and never passes the ends`() {
        assertNull(fractionOf(null, 10.0))
        assertNull(fractionOf(1.0, 0.0))
        assertNull(fractionOf(Double.NaN, 10.0))
        assertEquals(0.5f, fractionOf(432.0, 864.0)!!, 0.0001f)
        assertEquals(1f, fractionOf(12.0, 10.0)!!, 0.0001f)
        assertEquals(0f, fractionOf(-1.0, 10.0)!!, 0.0001f)
    }

    @Test
    fun `a trail keeps the last values and the gaps`() {
        val trail = Trail(3)
        listOf(1.0, null, 2.0, 3.0).forEach { trail.add("a", it) }
        assertEquals(listOf(null, 2.0, 3.0), trail.of("a"))
        assertEquals(emptyList<Double?>(), trail.of("b"))
    }
}
