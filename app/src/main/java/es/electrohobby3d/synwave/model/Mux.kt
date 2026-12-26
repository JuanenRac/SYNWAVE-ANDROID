// =============================================================================
// SYNWAVE - Mux.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The multiplex as it runs on the computer (GET /api/mux-status), which only reads, and the remote control of the DAB
// multiplexer (GET and POST /api/multiplex/control), whose orders are built here and always carry their confirmation.
// What the server does not say stays unknown.
package es.electrohobby3d.synwave.model

import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.text(name: String): String? = if (isNull(name) || !has(name)) null else optString(name)

private fun JSONObject.figure(name: String): Double? = if (isNull(name) || !has(name)) null else optDouble(name).takeIf { it.isFinite() }

private fun JSONObject.whole(name: String): Long? = figure(name)?.toLong()

private fun JSONObject.flag(name: String): Boolean? = if (isNull(name) || !has(name)) null else optBoolean(name)

private fun JSONArray?.words(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }

/** RMS of each side in dBFS; [sound] is null when nobody says. */
data class MuxSound(val sound: Boolean?, val left: Double?, val right: Double?)

private fun soundOf(data: JSONObject): MuxSound {
    val rms = data.optJSONArray("rms_dbfs")
    fun side(index: Int): Double? = rms?.takeIf { !it.isNull(index) }?.optDouble(index)?.takeIf { it.isFinite() }
    return MuxSound(data.flag("sound"), side(0), side(1))
}

data class MuxStation(
    val id: Int?,
    val name: String,
    val enabled: Boolean,
    val onAir: String,
    val bitrateKbps: Double?,
    val sound: MuxSound,
    val alarms: List<String>,
)

data class MuxSubchannel(val id: Long?, val bitrateKbps: Double?, val sound: MuxSound)

data class MuxDestination(val id: String, val kind: String, val packets: Long?, val connected: Boolean?)

data class MuxChain(
    val channel: Int,
    val link: String,
    val state: String,
    val ensemble: String?,
    val frames: Long?,
    val alarms: List<String>,
    val reconfiguring: Boolean?,
    val reconfigurations: Long?,
    val total: Int,
    val withSound: Int,
    val subchannels: List<MuxSubchannel>,
    val destinations: List<MuxDestination>,
)

/** A file written by the multiplex; a null size is a file that is not there. */
data class MuxFile(val kind: String, val name: String, val bytes: Long?, val bytesPerSecond: Long?, val ageMs: Long?)

/** [state] is running, not_running or unknown; [cpuPercent] is of one processor. */
data class MuxService(val unit: String, val state: String, val memoryBytes: Long?, val cpuPercent: Double?)

data class MuxSupervision(
    val origin: String,
    val stationsEnabled: Boolean,
    val stationsLink: String,
    val output: Boolean?,
    val channel: String?,
    val chainState: String?,
    val stationsTotal: Int,
    val stationsWithSound: Int,
    val stations: List<MuxStation>,
    val chains: List<MuxChain>,
    val files: List<MuxFile>,
    val services: List<MuxService>,
    val cpus: Int,
    val load: Double,
    val memoryFree: Long,
    val memoryTotal: Long,
) {
    val simulated: Boolean get() = origin != "MEASURED"
}

private fun alarmCodes(list: JSONArray?): List<String> =
    if (list == null) emptyList() else (0 until list.length()).map { list.optJSONObject(it)?.text("code") ?: list.optString(it) }

fun muxSupervisionOf(data: JSONObject): MuxSupervision? {
    val stations = data.optJSONObject("stations") ?: return null
    val host = data.optJSONObject("host") ?: JSONObject()
    return MuxSupervision(
        data.text("origin") ?: "SIMULATED", stations.optBoolean("enabled"), stations.text("link") ?: "off", stations.flag("output"),
        stations.text("channel"), stations.text("chain_state"), stations.optInt("total"), stations.optInt("with_sound"),
        stations.optJSONArray("list").map {
            MuxStation(
                it.whole("id")?.toInt(), it.text("name").orEmpty(), it.optBoolean("enabled"), it.text("on_air").orEmpty(),
                it.figure("bitrate_kbps"), soundOf(it), it.optJSONArray("alarms").words(),
            )
        },
        data.optJSONArray("chains").map { chain ->
            MuxChain(
                chain.optInt("channel"), chain.text("link") ?: "off", chain.text("state").orEmpty(), chain.text("ensemble"),
                chain.whole("frames"), alarmCodes(chain.optJSONArray("alarms")), chain.flag("reconfiguring"), chain.whole("reconfigurations"),
                chain.optInt("total"), chain.optInt("with_sound"),
                chain.optJSONArray("list").map { MuxSubchannel(it.whole("id"), it.figure("bitrate_kbps"), soundOf(it)) },
                chain.optJSONArray("edi_destinations").map {
                    MuxDestination(it.text("id").orEmpty(), it.text("kind").orEmpty(), it.whole("packets"), it.flag("connected"))
                },
            )
        },
        data.optJSONArray("outputs").map {
            MuxFile(it.text("kind").orEmpty(), it.text("name").orEmpty(), it.whole("bytes"), it.whole("bytes_per_s"), it.whole("age_ms"))
        },
        data.optJSONArray("services").map {
            MuxService(it.text("unit").orEmpty(), it.text("state") ?: "unknown", it.whole("memory_bytes"), it.figure("cpu_percent"))
        },
        host.optInt("cpus"), host.figure("load_1m") ?: 0.0, host.whole("memory_free_bytes") ?: 0, host.whole("memory_total_bytes") ?: 0,
    )
}

/** How full a meter is for an RMS level, on a scale of -60 to 0 dBFS; null without a reading. */
fun rmsFill(dbfs: Double?): Float? = dbfs?.takeIf { it.isFinite() }?.let { ((it + 60.0) / 60.0).coerceIn(0.0, 1.0).toFloat() }

fun rmsTone(dbfs: Double?): Tone = when {
    dbfs == null || !dbfs.isFinite() -> Tone.IDLE
    dbfs >= -6.0 -> Tone.BAD
    dbfs >= -18.0 -> Tone.WARN
    else -> Tone.GOOD
}

fun serviceTone(state: String): Tone = when (state) {
    "running" -> Tone.GOOD
    "not_running" -> Tone.BAD
    else -> Tone.IDLE
}

// ---- remote control ---------------------------------------------------------

data class MuxControlSubchannel(val id: Int, val bitrateKbps: Double?)

data class MuxControlService(val sid: Long, val label: String) {
    val sidHex: String get() = java.lang.Long.toHexString(sid).uppercase(java.util.Locale.ROOT)
}

/** [link] is off, ok, unreachable or not_authorised; [configured] are the channels that have a remote control. */
data class MuxControl(
    val enabled: Boolean,
    val channel: Int,
    val link: String,
    val ensemble: String?,
    val mode: Int?,
    val subchannels: List<MuxControlSubchannel>,
    val services: List<MuxControlService>,
    val reconfiguring: Boolean?,
    val reconfigurations: Long?,
    val updates: Long?,
    val refused: String?,
    val configured: List<Int>,
)

fun muxControlOf(data: JSONObject): MuxControl? {
    if (!data.has("link")) return null
    val ensemble = data.optJSONObject("ensemble")
    return MuxControl(
        data.optBoolean("enabled"), data.optInt("channel", 1), data.text("link") ?: "off", ensemble?.text("label"),
        ensemble?.figure("mode")?.toInt(),
        data.optJSONArray("subchannels").map { MuxControlSubchannel(it.optInt("id"), it.figure("bitrate_kbps")) },
        data.optJSONArray("services").map { MuxControlService(it.optLong("sid"), it.text("label").orEmpty()) },
        data.flag("reconfiguring"), data.whole("reconfigurations"), data.whole("multiplex_updates"), data.text("multiplex_refused"),
        data.optJSONArray("channels").map { it.takeIf { one -> one.optBoolean("configured") }?.optInt("channel") ?: 0 }.filter { it > 0 },
    )
}

val MUX_ANNOUNCEMENTS = listOf("alarm", "traffic", "transport", "warning", "news", "weather", "event", "special", "programme", "sport", "finance")

const val MUX_LABEL_MAX = 16
const val MUX_SHORT_MAX = 8

/** A label of the multiplexer: 1 to [max] printable characters without quotes, which it cannot take. */
fun muxLabel(text: String, max: Int = MUX_LABEL_MAX): Boolean =
    text.isNotEmpty() && text.length <= max && text.none { it.isISOControl() || it.isSurrogate() || it == '"' }

private fun order(name: String, channel: Int): JSONObject = JSONObject().put("order", name).put("channel", channel).put("confirm", true)

private val SID = Regex("[0-9A-Fa-f]{1,8}")

/** A null [sid] renames the multiplex itself. A blank short label is left out. */
fun muxLabelBody(channel: Int, sid: String?, label: String, short: String): String? {
    if (!muxLabel(label) || short.isNotEmpty() && !muxLabel(short, MUX_SHORT_MAX) || sid != null && !SID.matches(sid)) return null
    val body = order("label", channel).put("label", label)
    if (sid != null) body.put("sid", sid)
    if (short.isNotEmpty()) body.put("short_label", short)
    return body.toString()
}

/** A null [code] switches the programme type off. */
fun muxProgrammeTypeBody(channel: Int, sid: String, code: Int?): String? {
    if (!SID.matches(sid) || code != null && code !in 0..31) return null
    return order("programme_type", channel).put("sid", sid).put("code", code ?: JSONObject.NULL).toString()
}

fun muxAnnouncementBody(channel: Int, cluster: Int, types: List<String>, subchannel: Int?, on: Boolean): String? {
    if (cluster !in 1..255) return null
    val body = order("announcement", channel).put("cluster", cluster).put("on", on)
    if (on) {
        if (types.isEmpty() || !types.all { it in MUX_ANNOUNCEMENTS } || subchannel == null || subchannel !in 0..63) return null
        body.put("types", JSONArray(types.distinct())).put("subchannel", subchannel)
    }
    return body.toString()
}

fun muxInputBody(channel: Int, subchannel: Int, on: Boolean): String? =
    if (subchannel !in 0..63) null else order("input", channel).put("subchannel", subchannel).put("on", on).toString()

fun muxDestinationBody(channel: Int, destination: Int, on: Boolean): String? =
    if (destination !in 1..16) null else order("destination", channel).put("destination", destination).put("on", on).toString()

/** Reload the configuration file, or reconfigure the multiplex. */
fun muxWholeBody(channel: Int, reconfigure: Boolean): String = order(if (reconfigure) "reconfigure" else "reload", channel).toString()
