// =============================================================================
// SYNWAVE - StationLevellers.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The loudness leveller of the DAB+ multiplex and of each station, as the station service says it. Nothing is offered
// with a service that does not publish it.
package es.electrohobby3d.synwave.model

import org.json.JSONObject

val STATION_LEVELLERS = listOf("synwave", "loudnorm")

/** [general] is the one of the multiplex, empty for the one of the service; [missing] are those that cannot run. */
data class Levellers(val general: String, val missing: Set<String>) {
    /** The ones that can be chosen: those that can run, and the one already asked for. */
    fun choices(asked: String): List<String> = STATION_LEVELLERS.filter { it !in missing || it == asked }
}

/** Null with a service that has no choice. */
fun levellersOf(report: JSONObject): Levellers? {
    if (report.isNull("leveller")) return null
    val can = report.optJSONObject("levellers")
    return Levellers(report.optString("leveller"), STATION_LEVELLERS.filter { can?.optBoolean(it, true) == false }.toSet())
}
