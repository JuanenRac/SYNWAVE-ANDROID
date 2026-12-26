// =============================================================================
// SYNWAVE - Equipment.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The offers after a mains cut or as reserve, the recorder and the black box, what each role may do and the plan of the
// additional carriers of RDS2. What the server does not say stays unknown. Nothing here has a way to the transmitter.
package es.electrohobby3d.synwave.model

import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.long0(name: String): Long? = if (isNull(name) || !has(name)) null else optLong(name)

private fun JSONObject.flag(name: String): Boolean? = if (isNull(name) || !has(name)) null else optBoolean(name)

private fun JSONArray?.words(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }

/** [state] is off, not_applicable, refused, waiting, offered or taken; [reason] is the sentence of the supervisor. */
data class Offer(val state: String, val reason: String)

/** [link] is off, unknown or ok. A null offer is one the server has no fresh answer about. */
data class Continuity(
    val enabled: Boolean,
    val available: Boolean,
    val link: String,
    val resume: Offer?,
    val standby: Offer?,
    val wasOnAir: Boolean?,
    val peerAlarm: String,
    val armEnabled: Boolean,
    val receives: Boolean,
    val sends: Boolean,
    val sentOk: Boolean?,
    val lastReport: String,
    val simulated: Boolean,
)

private fun offerOf(data: JSONObject?): Offer? = data?.let { Offer(it.optString("state"), it.textOrNull("reason").orEmpty()) }

fun continuityOf(data: JSONObject): Continuity? {
    if (!data.has("enabled")) return null
    val peer = data.optJSONObject("peer") ?: return null
    return Continuity(
        data.optBoolean("enabled"), data.optBoolean("available"), data.textOrNull("link") ?: "off",
        offerOf(data.optJSONObject("resume")), offerOf(data.optJSONObject("standby")), data.flag("was_on_air_at_cut"),
        data.textOrNull("peer_alarm").orEmpty(), data.optJSONObject("take")?.optBoolean("arm_enabled") == true,
        peer.optBoolean("receives"), peer.optBoolean("sends"), peer.flag("sent_ok"), peer.textOrNull("last_report_at").orEmpty(),
        data.optBoolean("simulated", true),
    )
}

/** The status of the recorder; [link] is off, ok or unreachable. */
data class Recorder(
    val enabled: Boolean,
    val link: String,
    val marksAlarms: Boolean,
    val marksLost: Long,
    val bytes: Long?,
    val droppedBytes: Long?,
    val errors: Long?,
    val noSpace: Boolean?,
    val marks: Long?,
    val codec: String,
    val codecFallback: Boolean?,
)

fun recorderOf(data: JSONObject): Recorder? {
    if (!data.has("enabled")) return null
    return Recorder(
        data.optBoolean("enabled"), data.textOrNull("link") ?: "off", data.optBoolean("mark_alarms"), data.optLong("marks_lost"),
        data.long0("bytes"), data.long0("dropped_bytes"), data.long0("errors"), data.flag("stopped_no_space"), data.long0("marks"),
        data.textOrNull("audio_codec").orEmpty(), data.flag("audio_fallback"),
    )
}

/** A file of the recorder; a null [endMs] is one still being written. */
data class Segment(val file: String, val stream: String, val startMs: Long, val endMs: Long?, val bytes: Long, val complete: Boolean, val marked: Boolean)

/** [next] is where the following page of the list begins, or null when there is no more. */
data class Segments(val items: List<Segment>, val next: Long?)

fun segmentsOf(data: JSONObject): Segments = Segments(
    data.optJSONArray("items").map {
        Segment(
            it.optString("file"), it.optString("stream"), it.optLong("start_ms"), it.long0("end_ms"), it.optLong("bytes"),
            it.optBoolean("complete"), it.optBoolean("marked"),
        )
    },
    data.long0("next_from_ms"),
)

data class RecorderMark(val timeMs: Long, val source: String, val text: String)

fun marksOf(data: JSONObject): List<RecorderMark> =
    data.optJSONArray("items").map { RecorderMark(it.optLong("t_ms"), it.optString("source"), it.optString("text")) }

/** A capture of the black box; only a capture that says it is not simulated is taken as real. */
data class Capture(
    val id: String,
    val cause: String,
    val complete: Boolean?,
    val simulated: Boolean,
    val bytes: Long,
    val writtenAt: String,
    val kept: Boolean,
)

data class BlackBox(val enabled: Boolean, val readable: Boolean?, val captures: List<Capture>, val capturing: Boolean, val writeErrors: Long)

fun blackBoxOf(data: JSONObject): BlackBox? {
    if (!data.has("captures")) return null
    val supervisor = data.optJSONObject("supervisor")
    return BlackBox(
        data.optBoolean("enabled"), data.flag("readable"),
        data.optJSONArray("captures").map {
            Capture(
                it.optString("id"), it.textOrNull("cause").orEmpty(), it.flag("complete"), it.flag("simulated") != false,
                it.optLong("bytes"), it.textOrNull("written_at").orEmpty(), it.optBoolean("kept"),
            )
        },
        supervisor?.optBoolean("capturing") == true, supervisor?.optLong("write_errors") ?: 0,
    )
}

const val MARK_MAX = 80

fun markBody(text: String, timeMs: Long): String? {
    val typed = text.trim()
    return if (typed.isEmpty() || typed.length > MARK_MAX) null else JSONObject().put("text", typed).put("t_ms", timeMs).toString()
}

fun keepBody(keep: Boolean): String = JSONObject().put("keep", keep).toString()

data class RoleUser(val actor: String, val disabled: Boolean)

data class RoleRights(val role: String, val permissions: List<String>, val users: List<RoleUser>)

/** What each role may do; [changed] are the actions whose list is not that of the security file. */
data class Roles(val actions: List<String>, val changed: List<String>, val roles: List<RoleRights>)

fun rolesOf(data: JSONObject): Roles? {
    val roles = data.optJSONArray("roles") ?: return null
    return Roles(
        data.optJSONArray("actions").words(), data.optJSONArray("changed").words(),
        roles.map { role ->
            RoleRights(
                role.optString("role"), role.optJSONArray("permissions").words(),
                role.optJSONArray("users").map { RoleUser(it.optString("actor"), it.optBoolean("disabled")) },
            )
        },
    )
}

data class Rds2Carrier(val number: Int, val khz: Double, val levelKhz: Double)

/** The plan of the additional carriers of RDS2 as the server shows it; simulation only, never applied by an encoder. */
data class Rds2(
    val on: Boolean,
    val levelsKhz: List<Double>,
    val simulated: Boolean,
    val applied: Boolean,
    val capability: String,
    val totalKhz: Double,
    val order: List<String>,
    val carriers: List<Rds2Carrier>,
)

/** Peak deviation of one carrier and of all of them together, in kHz. */
const val RDS2_LEVEL_MAX_KHZ = 3.5
const val RDS2_TOTAL_MAX_KHZ = 7.5

/** Null with a server that has no plan of RDS2. [data] is the whole answer about RDS. */
fun rds2Of(data: JSONObject): Rds2? {
    val view = data.optJSONObject("rds2") ?: return null
    val plan = data.optJSONObject("settings")?.optJSONObject("rds2")
    val levels = plan?.optJSONArray("levels_khz")
    return Rds2(
        plan?.optBoolean("on") == true,
        if (levels == null) emptyList() else (0 until levels.length()).map { levels.optDouble(it) },
        view.optBoolean("simulated", true), view.optBoolean("applied"), view.textOrNull("capability").orEmpty(), view.optDouble("total_khz", 0.0),
        view.textOrNull("order").orEmpty().lines().filter { it.isNotBlank() },
        view.optJSONArray("carriers").map { Rds2Carrier(it.optInt("number"), it.optDouble("khz"), it.optDouble("level_khz")) },
    )
}
