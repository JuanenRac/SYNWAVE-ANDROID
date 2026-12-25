// =============================================================================
// SYNWAVE - Safety.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The ceiling of the output level and the channels that tell of alarms. Nothing here arms or transmits.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.network.Command
import org.json.JSONObject

const val LEVEL_CEILING = "level_ceiling"
const val CEILING_MIN_DBM = -100.0
const val CEILING_MAX_DBM = 40.0
const val LIMIT_MIN_DB = -60.0

/** [level] is null when no ceiling is in force, or none can be read. */
data class Ceiling(val level: Double?, val setBy: String, val setAt: String, val simulated: Boolean)

fun ceilingOf(data: JSONObject): Ceiling? = if (!data.has("level_dbm")) null else Ceiling(
    if (data.isNull("level_dbm")) null else data.optDouble("level_dbm").takeIf { it.isFinite() },
    data.textOrNull("set_by").orEmpty(), data.textOrNull("set_at").orEmpty(), data.optBoolean("simulated"),
)

/** A ceiling as typed, rounded to tenths; null when it is out of range. */
fun parseCeiling(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()
    ?.takeIf { it >= CEILING_MIN_DBM && it <= CEILING_MAX_DBM }?.let { Math.round(it * 10) / 10.0 }

/** The confirmation goes only with a raise, or the first one: if the ceiling went down meanwhile, the server refuses it. */
fun ceilingCommand(from: Double?, to: Double) = Command(
    "/api/v1/transmitter/level-ceiling", "ceiling.set", "transmitter",
    JSONObject().put("level_dbm", to).put("confirm", from == null || to > from),
)

/** The licensed limit of the output level in dB: empty takes it away; null when what is typed is not a limit. */
fun limitBody(revision: Long, typed: String): String? {
    val text = typed.trim().replace(',', '.')
    val value: Any = if (text.isEmpty()) JSONObject.NULL else text.toDoubleOrNull()?.takeIf { it >= LIMIT_MIN_DB && it <= 0.0 } ?: return null
    return JSONObject().put("base_revision", revision).put("max_level_db", value).toString()
}

data class NoticeChannel(
    val id: String,
    val enabled: Boolean,
    val waiting: Int,
    val sent: Int,
    val dropped: Int,
    val failing: Boolean,
    val lastSent: String,
    val lastError: String,
)

data class Notices(val minSeverity: String, val escalateMinutes: Int, val channels: List<NoticeChannel>)

fun noticesOf(data: JSONObject): Notices? = data.optJSONArray("channels")?.let {
    Notices(
        data.optString("min_severity"), data.optInt("escalate_minutes"),
        data.optJSONArray("channels").map { one ->
            NoticeChannel(
                one.optString("id"), one.optBoolean("enabled"), one.optInt("waiting"), one.optInt("sent"), one.optInt("dropped"),
                one.optBoolean("failing"), one.textOrNull("last_sent_at").orEmpty(), one.textOrNull("last_error").orEmpty(),
            )
        },
    )
}

fun testNoticeCommand(channel: String) =
    Command("/api/v1/notifications/test", "notifications.test", channel, JSONObject().put("channel", channel))
