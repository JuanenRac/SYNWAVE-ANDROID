// =============================================================================
// SYNWAVE - StationEncoders.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The encoder of a streaming station: which ones the station service says it has and what each one can do. Nothing is
// offered that it does not publish.
package es.electrohobby3d.synwave.model

import org.json.JSONArray
import org.json.JSONObject

private fun JSONArray?.words(): List<String> = (0 until (this?.length() ?: 0)).map { this!!.optString(it) }

/** [modes] maps a channel mode to the bit rates (kbit/s) the encoder takes with it, for one codec. */
data class EncoderCapability(
    val id: String,
    val name: String,
    val installed: Boolean,
    val modes: Map<String, Map<String, List<Int>>>,
    /** The psychoacoustic models and the codecs they apply to; empty when the encoder has none. */
    val psyModels: List<String> = emptyList(),
    val psyCodecs: List<String> = emptyList(),
)

/** What a station service says about its encoders; [installed] is null with a service that does not publish them. */
data class Encoders(
    val installed: Map<String, Boolean>?,
    val capabilities: List<EncoderCapability>,
    val general: String,
)

val STATION_ENCODERS = listOf("synwave", "odr")
val PSY_MODELS = listOf("improved", "classic", "tuned")

fun encoderName(kind: String): String = when (kind) {
    "synwave" -> "SYNWAVE-ENCODER"
    "odr" -> "ODR-AudioEnc"
    else -> kind
}

fun encodersOf(report: JSONObject): Encoders {
    val installed = report.optJSONObject("encoders")?.let { has -> STATION_ENCODERS.associateWith { has.optBoolean(it) } }
    val capabilities = report.optJSONArray("encoder_capabilities").map { one ->
        val codecs = one.optJSONObject("codecs") ?: JSONObject()
        val modes = codecs.keys().asSequence().associateWith { codec ->
            val taken = codecs.optJSONObject(codec)?.optJSONObject("channel_modes") ?: JSONObject()
            taken.keys().asSequence().associateWith { mode ->
                val rates = taken.optJSONArray(mode)
                (0 until (rates?.length() ?: 0)).map { rates!!.optInt(it) }
            }
        }
        val psy = one.optJSONArray("options").map { it }.firstOrNull { it.optString("field") == "psy_model" }
        EncoderCapability(
            one.optString("id"), one.optString("name").ifEmpty { encoderName(one.optString("id")) }, one.optBoolean("installed"), modes,
            psy?.optJSONArray("values").words().filter { it in PSY_MODELS }, psy?.optJSONArray("codecs").words(),
        )
    }
    return Encoders(installed, capabilities, report.optString("encoder"))
}

/** Why a choice of encoder cannot work for a station, or null. The server has the last word. */
enum class EncoderProblem { NOT_INSTALLED, BIT_RATE }

fun Encoders.problem(chosen: String, codec: String, mode: String, bitrate: Int?): EncoderProblem? {
    val effective = chosen.ifEmpty { general }
    if (effective !in STATION_ENCODERS) return null
    if (installed?.get(effective) == false) return EncoderProblem.NOT_INSTALLED
    val able = capabilities.firstOrNull { it.id == effective } ?: return null
    val taken = able.modes[codec] ?: return EncoderProblem.BIT_RATE
    val rates = taken[mode] ?: return EncoderProblem.BIT_RATE
    return if (bitrate != null && bitrate !in rates) EncoderProblem.BIT_RATE else null
}

/** The psychoacoustic models the encoder that would code the station takes with its codec; empty when it takes none. */
fun Encoders.psyFor(chosen: String, codec: String): List<String> {
    val able = capabilities.firstOrNull { it.id == chosen.ifEmpty { general } } ?: return emptyList()
    return if (codec in able.psyCodecs) able.psyModels else emptyList()
}

/** True when the service takes the psychoacoustic field at all. */
val Encoders.takesPsy: Boolean get() = capabilities.any { it.psyModels.isNotEmpty() }
