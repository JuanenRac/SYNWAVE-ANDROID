// =============================================================================
// SYNWAVE - Analyzer.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The receive-only RF analyzer as SYNWAVE-SERVER passes it on. A level is in dBFS, not calibrated; a missing one is null.
package es.electrohobby3d.synwave.model

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToLong

/** The tuner as the analyzer says it is set. */
data class Tuning(val tunable: Boolean, val frequencyHz: Long, val sampleRateHz: Long, val gainDb: Double)

data class Band(val name: String, val startHz: Long, val stopHz: Long)

/** A signal the analyzer found. [name] is its band or its DAB block, empty when it has none. */
data class Signal(val frequencyHz: Long, val peakDbfs: Double, val snrDb: Double?, val name: String)

/** [link] is how the server reaches the analyzer: "ok" or why not. [state] is the one of the measurement. */
data class AnalyzerSummary(
    val enabled: Boolean,
    val link: String,
    val state: String = "",
    val stale: Boolean = false,
    val simulated: Boolean? = null,
    val tuning: Tuning? = null,
    val signals: List<Signal> = emptyList(),
)

data class Spectrum(
    val firstHz: Double,
    val binHz: Double,
    val levels: List<Double>,
    val maxHold: List<Double>,
    val average: List<Double>,
    val bands: List<Band>,
    val simulated: Boolean?,
) {
    val lastHz: Double get() = firstHz + binHz * levels.size

    /** The strongest level within two bins of a frequency; null outside what the receiver sees. */
    fun levelAt(frequencyHz: Long): Double? {
        val at = ((frequencyHz - firstHz) / binHz).roundToLong()
        if (at < 0 || at >= levels.size) return null
        return levels.subList(maxOf(0, at.toInt() - 2), minOf(levels.size, at.toInt() + 3)).maxOrNull()
    }
}

private fun JSONObject.number(name: String): Double? = if (isNull(name)) null else optDouble(name).takeIf { it.isFinite() }

private fun JSONObject.word(name: String): String = if (isNull(name)) "" else optString(name)

private fun JSONArray?.levels(): List<Double> = (0 until (this?.length() ?: 0)).map { this?.optDouble(it, -200.0)?.takeIf { v -> v.isFinite() } ?: -200.0 }

private fun JSONArray?.objects(): List<JSONObject> = (0 until (this?.length() ?: 0)).mapNotNull { this?.optJSONObject(it) }

fun analyzerOf(data: JSONObject): AnalyzerSummary {
    val reading = data.optJSONObject("reading")
    val head = AnalyzerSummary(data.optBoolean("enabled"), data.optString("link"))
    if (reading == null) return head
    val tuning = reading.optJSONObject("tuning")?.let {
        Tuning(it.optBoolean("tunable"), it.optLong("frequency_hz"), it.optLong("sample_rate_hz"), it.optDouble("gain_db", 0.0))
    }
    val signals = reading.optJSONArray("signals").objects().mapNotNull {
        val frequency = it.number("frequency_hz") ?: return@mapNotNull null
        Signal(frequency.roundToLong(), it.number("peak_dbfs") ?: return@mapNotNull null, it.number("snr_estimate_db"), it.word("dab_block").ifEmpty { it.word("band") })
    }
    return head.copy(
        state = reading.word("state"),
        stale = reading.optBoolean("stale"),
        simulated = if (reading.isNull("simulated")) null else reading.optBoolean("simulated"),
        tuning = tuning,
        signals = signals,
    )
}

/** Null while there is no spectrum, or when its frequencies are not known. */
fun spectrumOf(data: JSONObject): Spectrum? {
    val reading = data.optJSONObject("reading") ?: return null
    val spectrum = reading.optJSONObject("spectrum") ?: return null
    val center = spectrum.number("center_hz") ?: return null
    val offset = spectrum.number("first_offset_hz") ?: return null
    val bin = spectrum.number("bin_hz")?.takeIf { it > 0 } ?: return null
    val levels = spectrum.optJSONArray("levels").levels()
    if (levels.isEmpty()) return null
    return Spectrum(
        center + offset, bin, levels, spectrum.optJSONArray("max_hold").levels(), spectrum.optJSONArray("average").levels(),
        spectrum.optJSONArray("bands").objects().map { Band(it.optString("name"), it.optLong("start_hz"), it.optLong("stop_hz")) },
        if (reading.isNull("simulated")) null else reading.optBoolean("simulated"),
    )
}

/** The rows of the waterfall, the newest first. */
fun waterfallOf(data: JSONObject): List<List<Double>> =
    data.optJSONObject("reading")?.optJSONArray("rows").objects().map { it.optJSONArray("levels").levels() }.asReversed()

/** MHz as typed, with a point or a comma, within what the receiver tunes; null otherwise. */
fun parseMegahertz(text: String): Long? {
    val mhz = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    return if (mhz >= 24.0 && mhz <= 1766.0) (mhz * 1_000_000.0).roundToLong() else null
}

fun parseGain(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 && it <= 50.0 }
