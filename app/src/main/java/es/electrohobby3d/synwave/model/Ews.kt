// =============================================================================
// SYNWAVE - model/Ews.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The FM emergency warning of GET /api/v1/ews. The phone shows it and may end it; it never launches one.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.network.Command
import org.json.JSONObject

data class Ews(
    val enabled: Boolean,
    val active: Boolean,
    val until: String,
    val actor: String,
    val text: String,
    val audio: Boolean,
    val rds: Boolean,
    val broadcastFailed: Boolean,
    val simulated: Boolean,
)

private fun JSONObject.said(name: String): String = if (isNull(name)) "" else optString(name)

fun ewsOf(data: JSONObject) = Ews(
    data.optBoolean("enabled"), data.optBoolean("active"), data.said("until"), data.said("actor"), data.said("text"),
    data.optBoolean("audio"), data.optBoolean("rds"), data.said("broadcast") == "failed", data.optBoolean("simulated"),
)

fun endEwsCommand() = Command("/api/v1/ews", "ews.stop", "ews", JSONObject().put("confirm", true))
