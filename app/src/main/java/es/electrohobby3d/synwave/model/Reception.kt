// =============================================================================
// SYNWAVE - Reception.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The EDI reception of the server (GET /api/reception) and its switches. Data streams only: nothing here is radio.
package es.electrohobby3d.synwave.model

import org.json.JSONObject

data class ReceivedService(val sid: String, val label: String, val what: String, val selected: Boolean, val problem: String)

data class Reception(
    val enabled: Boolean,
    val link: String,
    val status: String,
    val ensemble: String,
    val control: Boolean,
    val multicast: Boolean,
    val announce: Boolean,
    val readLabels: Boolean,
    val pcm: Boolean,
    val services: List<ReceivedService>,
)

private fun JSONObject.said(name: String): String = if (isNull(name)) "" else optString(name)

fun receptionOf(data: JSONObject): Reception {
    val reading = data.optJSONObject("reading")
    val switches = reading?.optJSONObject("switches")
    val list = reading?.optJSONArray("services")
    val services = (0 until (list?.length() ?: 0)).mapNotNull { list?.optJSONObject(it) }.mapNotNull { one ->
        val sid = one.said("sid")
        if (sid.isEmpty()) return@mapNotNull null
        val rate = one.optInt("bitrate_kbps", 0)
        val what = listOf(one.said("codec"), if (rate > 0) "$rate kbit/s" else "").filter { it.isNotEmpty() }.joinToString(" ")
        ReceivedService(sid, one.said("label"), what, one.optBoolean("selected"), one.said("problem"))
    }
    return Reception(
        data.optBoolean("enabled"), data.optString("link"), reading?.said("status").orEmpty(),
        reading?.optJSONObject("ensemble")?.said("label").orEmpty(), reading?.optBoolean("control") == true,
        switches?.optBoolean("multicast") == true, switches?.optBoolean("announce") == true, switches?.optBoolean("read_labels") == true,
        switches?.optString("format") == "pcm", services,
    )
}

/** The body of POST /api/reception/switch; [sid] only with "send". */
fun receptionSwitch(name: String, value: Any, sid: String? = null): String =
    JSONObject().put("name", name).put("value", value).also { if (sid != null) it.put("sid", sid) }.toString()
