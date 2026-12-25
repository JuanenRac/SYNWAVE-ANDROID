// =============================================================================
// SYNWAVE - model/Meter.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The movement of a level meter, the same as on the screen of the equipment (SYNWAVE-HMI, core/meter.hpp): a scale of
// -60 to 0 dBFS, a bar that rises almost at once and falls at a steady rate, an average that moves more slowly and a
// held peak that waits and then falls. A meter without a reading is empty: it never keeps the last level as if it were
// live.
package es.electrohobby3d.synwave.model

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

private const val ATTACK_MS = 30f
private const val FALL_DB_PER_S = 20f
private const val AVERAGE_MS = 200f
private const val HOLD_MS = 1_500L

/** Segments of a meter, 1.25 dB each. */
const val METER_SEGMENTS = 48

class Ballistics {
    var peak = METER_FLOOR_DB.toFloat()
        private set
    var average = METER_FLOOR_DB.toFloat()
        private set
    var hold = METER_FLOOR_DB.toFloat()
        private set
    var present = false
        private set
    private var heldMs = 0L
    private var settled = true

    /** True once nothing will move until another reading arrives. */
    val still: Boolean get() = settled

    /** [dtMs] after the last step, towards the latest reading in dBFS. */
    fun step(toPeak: Double?, toAverage: Double?, dtMs: Long) {
        present = toPeak != null || toAverage != null
        val floor = METER_FLOOR_DB.toFloat()
        if (!present) {
            peak = floor
            average = floor
            hold = floor
            heldMs = 0
            settled = true
            return
        }
        val dt = dtMs.coerceIn(0L, 1_000L).toFloat()
        val wanted = (toPeak ?: toAverage!!).toFloat().coerceIn(floor, 0f)
        if (wanted >= peak) {
            peak += (wanted - peak) * (1f - exp(-dt / ATTACK_MS))
            if (wanted - peak < 0.05f) peak = wanted
        } else {
            peak = maxOf(wanted, peak - FALL_DB_PER_S * dt / 1_000f)
        }
        val mean = (toAverage?.toFloat() ?: wanted).coerceIn(floor, 0f)
        average += (mean - average) * (1f - exp(-dt / AVERAGE_MS))
        if (abs(mean - average) < 0.05f) average = mean
        if (peak >= hold) {
            hold = peak
            heldMs = 0
        } else {
            heldMs += dtMs
            if (heldMs > HOLD_MS) hold = maxOf(peak, hold - FALL_DB_PER_S * dt / 1_000f)
        }
        settled = peak == wanted && average == mean && hold == peak
    }
}

/** How many segments are lit up to [level]; none at the floor. */
fun segmentsOf(level: Float): Int = (meterFill(level.toDouble()) * METER_SEGMENTS).roundToInt()

/** The level at the start of a segment, which gives its zone. */
fun segmentStart(segment: Int): Double = METER_FLOOR_DB + segment * (-METER_FLOOR_DB / METER_SEGMENTS)
