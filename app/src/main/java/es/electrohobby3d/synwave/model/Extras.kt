// =============================================================================
// SYNWAVE - Extras.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Traffic announcements, RDS data sources, what the chain is broadcasting and the verdicts of the RF analyzer. What the
// server does not say stays unknown: no figure is filled in.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.network.Command
import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.doubleOrNull(name: String): Double? = if (isNull(name) || !has(name)) null else optDouble(name).takeIf { it.isFinite() }

private fun JSONObject.boolOrNull(name: String): Boolean? = if (isNull(name) || !has(name)) null else optBoolean(name)

/** [station] is the pi of another network the announcement is for; null for the own station. */
data class Announcement(val station: String?, val actor: String, val until: String)

/** A station an announcement can be given for: null [pi] for the own one. */
data class TrafficStation(val pi: String?, val name: String)

data class Traffic(val carriers: List<TrafficStation>, val running: List<Announcement>)

/** Null with a server without announcements. Only a station that carries traffic programmes (TP) can give one. */
fun trafficOf(data: JSONObject): Traffic? {
    val running = data.optJSONArray("announcements") ?: return null
    val settings = data.optJSONObject("settings") ?: return null
    val own = if (settings.optBoolean("tp")) listOf(TrafficStation(null, settings.textOrNull("ps").orEmpty())) else emptyList()
    val others = settings.optJSONArray("other_stations").map { it }.filter { it.optBoolean("tp") && it.textOrNull("pi") != null }
        .map { TrafficStation(it.textOrNull("pi"), it.textOrNull("ps") ?: it.textOrNull("pi").orEmpty()) }
    return Traffic(own + others, running.map { Announcement(it.textOrNull("station"), it.textOrNull("actor").orEmpty(), it.textOrNull("until").orEmpty()) })
}

const val TRAFFIC_MINUTES_MAX = 60

fun trafficCommand(on: Boolean, minutes: Int?, station: String?): Command {
    val body = JSONObject().put("on", on)
    if (minutes != null) body.put("minutes", minutes)
    if (station != null) body.put("station", station)
    return Command("/api/v1/rds/traffic", "rds.traffic", "rds", body)
}

/** [status] is off, fresh, stale or waiting. */
data class RdsSourceState(val id: String, val name: String, val type: String, val enabled: Boolean, val status: String, val error: String, val shown: String)

/** [kept] holds every source as the server sent it, so that all of them go back when one is switched. */
data class RdsSources(val revision: Long, val sources: List<RdsSourceState>, private val kept: JSONArray) {
    /** What the server takes with the source [id] switched; null when there is no such source. */
    fun switched(id: String, enabled: Boolean): String? {
        if (sources.none { it.id == id }) return null
        val all = JSONArray()
        for (index in 0 until kept.length()) {
            val one = JSONObject(kept.getJSONObject(index).toString())
            listOf("has_password", "status", "error", "age_s", "shown").forEach { one.remove(it) }
            // An empty password keeps the one the server holds, while the address and the kind are the same.
            one.put("password", "")
            if (one.optString("id") == id) one.put("enabled", enabled)
            all.put(one)
        }
        return JSONObject().put("base_revision", revision).put("sources", all).toString()
    }
}

fun rdsSourcesOf(data: JSONObject): RdsSources? {
    val sources = data.optJSONArray("sources") ?: return null
    return RdsSources(
        data.optLong("revision", -1),
        sources.map {
            RdsSourceState(
                it.optString("id"), it.textOrNull("name") ?: it.optString("id"), it.optString("type"), it.optBoolean("enabled"),
                it.textOrNull("status") ?: "off", it.textOrNull("error").orEmpty(), it.optJSONObject("shown")?.textOrNull("radiotext").orEmpty(),
            )
        },
        sources,
    )
}

/** What the chain that broadcasts says of itself. [link] is off, ok, stale or unreadable; figures only with ok. */
data class OnAirChain(
    val enabled: Boolean,
    val link: String,
    val simulated: Boolean,
    val peakHz: Double?,
    val limitHz: Double?,
    val overLimitMs: Double?,
    val powerDbr: Double?,
    val stereo: Boolean?,
    val pilotHz: Double?,
    val rdsDeviationHz: Double?,
    val rdsSynchronised: Boolean?,
    val ps: String,
    val radiotext: String,
    val ewsActive: Boolean?,
    val packets: Long?,
    val outputErrors: Long?,
    val inputs: List<ChainInput>,
    val supervision: InputSupervision? = null,
)

data class ChainInput(val name: String, val health: String)

fun onAirChainOf(data: JSONObject): OnAirChain {
    val link = data.textOrNull("link") ?: "off"
    val mpx = data.optJSONObject("mpx")?.takeIf { link == "ok" }
    val rds = mpx?.optJSONObject("rds")
    val supervision = data.optJSONObject("supervision")?.takeIf { it.textOrNull("link") == "ok" }
    val state = supervision?.optJSONObject("state")
    return OnAirChain(
        data.optBoolean("enabled"), link, data.textOrNull("origin") == "SIMULATED",
        mpx?.doubleOrNull("deviation_peak_hz"), mpx?.doubleOrNull("limit_hz"), mpx?.doubleOrNull("over_limit_ms"), mpx?.doubleOrNull("power_dbr"),
        mpx?.boolOrNull("stereo"), mpx?.doubleOrNull("pilot_deviation_hz"), mpx?.doubleOrNull("rds_deviation_hz"), mpx?.boolOrNull("rds_synchronised"),
        rds?.textOrNull("ps").orEmpty(), rds?.textOrNull("rt").orEmpty(), data.optJSONObject("ews")?.boolOrNull("active"),
        state?.longOrNull("packets_sent"), state?.longOrNull("output_errors"),
        supervision?.optJSONArray("inputs").map { ChainInput(it.optString("input"), it.textOrNull("health").orEmpty()) },
        inputSupervisionOf(data.optJSONObject("supervision")),
    )
}

/** The DAB spectrum mask of the ITU as the analyzer judged it. A null [exceeded] is a verdict not given. */
data class MaskVerdict(val limits: String, val exceeded: Boolean?, val marginDb: Double?, val offsetHz: Double?, val simulated: Boolean)

fun maskVerdictOf(data: JSONObject): MaskVerdict? {
    val mask = data.optJSONObject("mask") ?: return null
    return MaskVerdict(
        mask.textOrNull("limits").orEmpty(), mask.boolOrNull("exceeded"), mask.doubleOrNull("worst_margin_db"),
        mask.doubleOrNull("worst_offset_hz"), mask.optBoolean("simulated"),
    )
}

/** [state] is off, unknown, ok or exceeded. */
data class LimitCheck(val id: String, val unit: String, val state: String, val value: String, val simulated: Boolean)

fun limitChecksOf(data: JSONObject): List<LimitCheck> = data.optJSONArray("checks").map {
    val value = it.doubleOrNull("value")?.let { number -> "%.1f".format(java.util.Locale.ROOT, number) }
    LimitCheck(it.optString("id"), it.textOrNull("unit").orEmpty(), it.textOrNull("state") ?: "unknown", value.orEmpty(), it.optBoolean("simulated"))
}

data class FmHistory(val coveredS: Long?, val peakHz: Double?, val overFraction: Double?, val mpxMaxDbr: Double?, val deviationPassed: Boolean?, val mpxPassed: Boolean?)

/** Null with the history off or with nothing measured. */
fun fmHistoryOf(data: JSONObject): FmHistory? {
    val history = data.optJSONObject("fm_history")?.takeIf { it.optBoolean("enabled") } ?: return null
    val figures = history.optJSONObject("statistics") ?: return null
    return FmHistory(
        figures.longOrNull("covered_s"), figures.doubleOrNull("peak_deviation_hz"), figures.doubleOrNull("over_77k_fraction"),
        figures.doubleOrNull("mpx_power_max_dbr"), figures.boolOrNull("deviation_passed"), figures.boolOrNull("mpx_passed"),
    )
}

data class CampaignRun(val campaign: String, val started: String, val status: String, val points: Int, val simulated: Boolean)

data class Campaigns(val running: String, val done: Int, val points: Int, val names: List<String>, val runs: List<CampaignRun>)

/** Null with the measurement campaigns off or not available. Read only: they are run from the Studio. */
fun campaignsOf(data: JSONObject): Campaigns? {
    val all = data.optJSONObject("campaigns")?.takeIf { it.optBoolean("enabled") && it.optBoolean("available", true) } ?: return null
    val running = all.optJSONObject("running")
    return Campaigns(
        running?.textOrNull("campaign").orEmpty(), running?.optInt("done") ?: 0, running?.optInt("points") ?: 0,
        all.optJSONArray("campaigns").map { it.optString("name") },
        all.optJSONArray("runs").map {
            CampaignRun(it.optString("campaign"), it.textOrNull("started_utc").orEmpty(), it.optString("status"), it.optInt("points"), it.optBoolean("simulated"))
        },
    )
}

/** An installation the server will run by itself at [at]. */
data class Scheduled(val component: String, val version: String, val at: String, val by: String)

fun scheduledOf(data: JSONObject): Scheduled? = data.optJSONObject("scheduled")?.let {
    Scheduled(it.optString("component"), it.optString("version"), it.textOrNull("at").orEmpty(), it.textOrNull("by").orEmpty())
}

/** A multiplex kept by name on the server. */
data class SavedMultiplex(val name: String, val stations: Int, val usedCu: Int)

/** The multiplex output and the saved multiplexes; a null [on] is a service that has no output order. */
data class MultiplexOutput(val on: Boolean?, val loaded: String, val modified: Boolean, val saved: List<SavedMultiplex>)

fun multiplexOutputOf(report: JSONObject): MultiplexOutput {
    val setup = report.optJSONObject("setup")
    return MultiplexOutput(
        report.boolOrNull("output"), setup?.textOrNull("name").orEmpty(), setup?.optBoolean("modified") == true,
        report.optJSONArray("setups").map { SavedMultiplex(it.optString("name"), it.optInt("stations"), it.optInt("used_cu")) },
    )
}
