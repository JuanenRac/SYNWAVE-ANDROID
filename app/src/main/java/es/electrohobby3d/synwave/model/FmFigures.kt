// =============================================================================
// SYNWAVE - FmFigures.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The figures of an FM signal: what the unit generates (telemetry) and what the RF analyzer hears on the air.
package es.electrohobby3d.synwave.model

import org.json.JSONObject

/** A scale of a figure: from [min] to [max], amber from [amber] and red from [red]. */
data class FigureScale(val min: Double, val max: Double, val amber: Double, val red: Double) {
    fun fill(value: Double?): Float = if (value == null) 0f else ((value - min) / (max - min)).coerceIn(0.0, 1.0).toFloat()

    /** 0 normal, 1 near the limit, 2 over it. */
    fun zone(value: Double): Int = if (value >= red) 2 else if (value >= amber) 1 else 0
}

/** Peak deviation in kHz; 75 kHz is the limit of the standard. */
val DEVIATION_SCALE = FigureScale(0.0, 100.0, 70.0, 75.0)

/** Pilot and RDS deviation in kHz; the pilot is nominally 6 to 7.5 kHz. */
val PILOT_SCALE = FigureScale(0.0, 10.0, 7.5, 8.25)
val RDS_SCALE = FigureScale(0.0, 10.0, 7.5, 8.25)

/** Multiplex power in dBr: 0 is the most that is allowed (ITU-R BS.412). */
val MPX_SCALE = FigureScale(-12.0, 6.0, -1.0, 0.0)

/** The FM figures of the RF analyzer. [status] is "ok" or why there are none. */
data class AnalyzerFm(
    val status: String,
    val simulated: Boolean,
    val stale: Boolean,
    val peakDeviationHz: Double?,
    val pilotDeviationHz: Double?,
    val pilotFrequencyHz: Double?,
    val rdsBandHz: Double?,
    val mpxPowerDbr: Double?,
    val overDeviation: Boolean?,
    val pi: String,
    val ps: String,
)

private fun JSONObject.figure(name: String): Double? = if (isNull(name)) null else optDouble(name).takeIf { it.isFinite() }

fun analyzerFmOf(data: JSONObject): AnalyzerFm? {
    val reading = data.optJSONObject("reading") ?: return null
    val fm = reading.optJSONObject("fm") ?: return null
    val rds = fm.optJSONObject("rds")
    return AnalyzerFm(
        fm.optString("status"), reading.optBoolean("simulated"), reading.optBoolean("stale"), fm.figure("peak_deviation_hz"),
        fm.figure("pilot_deviation_hz"), fm.figure("pilot_frequency_hz"), fm.figure("rds_band_rms_hz"), fm.figure("mpx_power_dbr"),
        if (fm.isNull("over_deviation")) null else fm.optBoolean("over_deviation"),
        rds?.textOrNull("pi").orEmpty(), rds?.textOrNull("ps").orEmpty(),
    )
}
