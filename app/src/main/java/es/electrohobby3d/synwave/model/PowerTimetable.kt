// =============================================================================
// SYNWAVE - PowerTimetable.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The output level by time of day (GET and POST /api/power/timetable). It only ever lowers the level and switches no RF.
package es.electrohobby3d.synwave.model

import org.json.JSONArray
import org.json.JSONObject

const val SLOTS_MAX = 32

/** [days] 1 Monday to 7 Sunday for a weekly slot; [date] YYYY-MM-DD for a dated one. */
data class LevelSlot(
    val enabled: Boolean = true,
    val levelDb: Double = -10.0,
    val from: String = "00:00",
    val to: String = "06:00",
    val priority: Int = 1,
    val days: List<Int> = emptyList(),
    val date: String = "",
)

data class PowerPlan(
    val enabled: Boolean = false,
    val week: List<LevelSlot> = emptyList(),
    val dates: List<LevelSlot> = emptyList(),
    val defaultDb: Double? = null,
    val rampSeconds: Int = 0,
)

/** What the server reports beside the timetable itself. [raw] keeps the override as it came. */
data class PowerDoc(
    val revision: Long,
    val plan: PowerPlan,
    val raw: JSONObject,
    val inForceDb: Double?,
    val limitDb: Double?,
    val reason: String,
    val simulated: Boolean,
)

private fun JSONObject.level(name: String): Double? = if (isNull(name)) null else optDouble(name).takeIf { it.isFinite() }

private fun slotOf(one: JSONObject) = LevelSlot(
    one.optBoolean("enabled"), one.optDouble("level_db", 0.0), one.optString("from"), one.optString("to"), one.optInt("priority"),
    one.optJSONArray("days")?.let { list -> (0 until list.length()).map { list.optInt(it) } }.orEmpty(), one.optString("date"),
)

private fun slotsOf(list: JSONArray?) = (0 until (list?.length() ?: 0)).mapNotNull { list?.optJSONObject(it) }.map(::slotOf)

fun powerDocOf(data: JSONObject): PowerDoc? {
    val table = data.optJSONObject("timetable") ?: return null
    val plan = PowerPlan(
        table.optBoolean("enabled"), slotsOf(table.optJSONArray("week")), slotsOf(table.optJSONArray("dates")),
        table.level("default_level_db"), table.optInt("ramp_seconds"),
    )
    return PowerDoc(
        data.optLong("revision", -1), plan, table, data.level("level_db"), data.level("max_level_db"), data.optString("reason"),
        data.optBoolean("simulated", true),
    )
}

private fun LevelSlot.json(dated: Boolean) = JSONObject().put("enabled", enabled).put("level_db", levelDb).put("from", from).put("to", to)
    .put("priority", priority).also { if (dated) it.put("date", date) else it.put("days", JSONArray(days.sorted())) }

/** The body of the POST; the override fields go back as they were read. */
fun powerBody(doc: PowerDoc, plan: PowerPlan): String {
    val table = JSONObject(doc.raw.toString())
        .put("enabled", plan.enabled)
        .put("week", JSONArray(plan.week.map { it.json(false) }))
        .put("dates", JSONArray(plan.dates.map { it.json(true) }))
        .put("default_level_db", plan.defaultDb ?: JSONObject.NULL)
        .put("ramp_seconds", plan.rampSeconds)
    return JSONObject().put("base_revision", doc.revision).put("timetable", table).toString()
}

private val TIME = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")
private val DATE = Regex("[0-9]{4}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])")

/** A level the server takes: -60 to 0 dB in tenths, and not above the licensed limit. */
fun levelFits(db: Double, limit: Double?): Boolean =
    db in -60.0..0.0 && Math.abs(db * 10 - Math.round(db * 10)) < 1e-6 && (limit == null || db <= limit)

fun slotFits(slot: LevelSlot, dated: Boolean, limit: Double?): Boolean =
    levelFits(slot.levelDb, limit) && TIME.matches(slot.from) && TIME.matches(slot.to) &&
        (if (dated) DATE.matches(slot.date) else slot.days.isNotEmpty() && slot.days.all { it in 1..7 })
