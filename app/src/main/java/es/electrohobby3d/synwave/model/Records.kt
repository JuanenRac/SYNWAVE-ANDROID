// =============================================================================
// SYNWAVE - Records.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// What the server keeps and judges, as it answers it: history of a reading, monthly report, checks before going on air and
// nodes. A figure the server does not give stays null: none is made up here.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.network.*
import org.json.JSONObject

data class HistoryPoint(val time: String, val value: Double?, val min: Double?, val max: Double?)

data class HistorySeries(val metric: String, val instance: String?, val unit: String, val simulated: Boolean, val points: List<HistoryPoint>) {
    val low: Double? get() = points.mapNotNull { it.min }.minOrNull()
    val high: Double? get() = points.mapNotNull { it.max }.maxOrNull()
}

private fun JSONObject.figure(name: String): Double? = if (isNull(name) || !has(name)) null else optDouble(name).takeIf { !it.isNaN() }

/** Only the origin HARDWARE is a real reading; everything else, and nothing said, is shown as simulated. */
fun historyOf(data: JSONObject): HistorySeries = HistorySeries(
    data.optString("metric_id"),
    data.textOrNull("instance"),
    data.textOrNull("unit").orEmpty(),
    data.optString("origin") != "HARDWARE",
    data.optJSONArray("points").map { HistoryPoint(it.optString("t"), it.figure("value"), it.figure("min"), it.figure("max")) },
)

data class MonthlyReport(
    val month: String,
    val complete: Boolean,
    val simulated: Boolean,
    val recordedHours: Double?,
    val onAirHours: Double?,
    val interruptions: Long?,
    val alarms: Long,
    val unacknowledged: Long,
)

fun reportOf(data: JSONObject): MonthlyReport {
    val readings = data.optJSONObject("readings") ?: JSONObject()
    val alarms = data.optJSONObject("alarms") ?: JSONObject()
    return MonthlyReport(
        data.optString("month"), data.optBoolean("complete"), data.optBoolean("simulated", true),
        readings.figure("recorded_hours"), readings.figure("on_air_hours"), readings.longOrNull("interruptions"),
        alarms.optLong("raised"), alarms.optLong("unacknowledged"),
    )
}

enum class CheckResult { PASS, WARNING, BLOCK, NOT_EVALUATED, NOT_APPLICABLE, UNKNOWN }

data class Check(val id: String, val group: String, val result: CheckResult)

data class Preflight(val checks: List<Check>, val ready: Boolean, val canArm: Boolean, val simulated: Boolean)

fun preflightOf(data: JSONObject): Preflight = Preflight(
    data.optJSONArray("checks").map { check ->
        Check(check.optString("id"), check.optString("group"), CheckResult.entries.firstOrNull { it.name == check.optString("result") } ?: CheckResult.UNKNOWN)
    },
    data.optBoolean("ready"),
    data.optBoolean("can_arm"),
    data.optBoolean("simulated", true),
)

data class NodeInfo(val id: String, val kind: String, val status: String, val enrolled: Boolean, val firmware: String?, val seenSecondsAgo: Long?)

data class Nodes(val simulated: Boolean, val nodes: List<NodeInfo>)

fun nodesOf(data: JSONObject): Nodes = Nodes(
    data.optBoolean("simulated", true),
    data.optJSONArray("nodes").map {
        NodeInfo(
            it.optString("node_id"), it.optString("kind"), it.optString("status"), it.optBoolean("enrolled"), it.textOrNull("firmware"),
            it.longOrNull("last_seen_age_ms")?.div(1000),
        )
    },
)
