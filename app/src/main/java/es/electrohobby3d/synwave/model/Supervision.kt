// =============================================================================
// SYNWAVE - Supervision.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The supervision of the primary and the backup input, as the server reads it (GET /api/broadcast). It only reads; a
// figure the report does not give stays unknown.
package es.electrohobby3d.synwave.model

import org.json.JSONObject

/** [health] is Healthy, Faulty or Unknown; [connected] is only said of a source over TCP. */
data class SupervisedInput(
    val name: String,
    val health: String,
    val open: Boolean,
    val connected: Boolean?,
    val counters: List<Pair<String, Long>>,
    val silentMs: Long?,
)

/** [link] is off, ok, stale or unreadable; the figures are only those of a report that is ok. */
data class InputSupervision(
    val enabled: Boolean,
    val link: String,
    val onAir: String?,
    val alarms: Long?,
    val changes: Long?,
    val packetsSent: Long?,
    val outputErrors: Long?,
    val tcpClients: Long?,
    val tcpRefused: Long?,
    val inputs: List<SupervisedInput>,
)

val INPUT_COUNTERS = listOf("good", "damaged", "blank", "lost", "duplicated", "reordered", "restarts", "refused")

private fun JSONObject.count(name: String): Long? = if (isNull(name) || !has(name)) null else (opt(name) as? Number)?.toLong()

fun inputSupervisionOf(data: JSONObject?): InputSupervision? {
    if (data == null) return null
    val link = data.textOrNull("link") ?: "off"
    val ok = link == "ok"
    val state = data.optJSONObject("state")?.takeIf { ok }
    val inputs = data.optJSONArray("inputs").takeIf { ok }.map { one ->
        SupervisedInput(
            one.textOrNull("input").orEmpty(), one.textOrNull("health") ?: "Unknown", one.optBoolean("open", true),
            if (one.isNull("connected") || !one.has("connected")) null else one.optBoolean("connected"),
            INPUT_COUNTERS.mapNotNull { key -> one.count(key)?.let { key to it } }, one.count("silent_ms"),
        )
    }
    return InputSupervision(
        data.optBoolean("enabled"), link, state?.textOrNull("on_air"), state?.count("alarms"), state?.count("changes"),
        state?.count("packets_sent"), state?.count("output_errors"), state?.count("tcp_clients"), state?.count("tcp_refused"), inputs,
    )
}
