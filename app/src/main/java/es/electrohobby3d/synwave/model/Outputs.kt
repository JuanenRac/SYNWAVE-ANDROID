// =============================================================================
// SYNWAVE - Outputs.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Every FM and DAB output at once, as GET /api/v1/outputs says. Nothing here talks to the network.
package es.electrohobby3d.synwave.model

import org.json.JSONArray
import org.json.JSONObject

/** One output; [name] is the station or ensemble name and [tune] the frequency in Hz or the block; null is unknown. */
data class Output(val band: String, val channel: Int, val enabled: Boolean, val tune: String?, val name: String?) {
    /** The setting that switches this output. */
    val setting: String get() = "$band.$channel.enabled"
}

private fun JSONObject.said(name: String): String? = if (isNull(name)) null else optString(name)

private fun listOfOutputs(band: String, list: JSONArray?, tune: String, name: String): List<Output> =
    (0 until (list?.length() ?: 0)).mapNotNull { list?.optJSONObject(it) }.map {
        Output(band, it.optInt("channel"), it.optBoolean("enabled"), it.said(tune), it.said(name))
    }

/** The FM stations first, then the DAB multiplexes, in the order of the server. */
fun outputsOf(data: JSONObject): List<Output> =
    listOfOutputs("fm", data.optJSONArray("fm"), "frequency_hz", "name") + listOfOutputs("dab", data.optJSONArray("dab"), "block", "label")
