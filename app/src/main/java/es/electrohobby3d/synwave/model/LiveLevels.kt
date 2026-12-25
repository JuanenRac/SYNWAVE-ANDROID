// =============================================================================
// SYNWAVE - LiveLevels.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The level stream of the server (GET /api/levels/stream): cutting it into events and reading each frame. A level that
// stopped arriving is not kept on screen.
package es.electrohobby3d.synwave.model

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.InputStream

/** Older than this, the stream says nothing. */
const val LIVE_STALE_MS = 1_200L
private const val LINE_MAX = 256 * 1024

data class LiveMeter(val peak: List<Double?>, val rms: List<Double?>, val simulated: Boolean)

private fun JSONArray?.sides(): List<Double?> =
    (0..1).map { side -> if (this == null || side >= length() || isNull(side)) null else optDouble(side).takeIf { it.isFinite() } }

/** The meters of one `levels` event by their id; null when the text is not one. */
fun levelFrameOf(data: String): Map<String, LiveMeter>? {
    val list = try {
        JSONObject(data).optJSONArray("meters")
    } catch (_: JSONException) {
        null
    } ?: return null
    return (0 until list.length()).mapNotNull { list.optJSONObject(it) }.associate {
        it.optString("id") to LiveMeter(it.optJSONArray("peak_dbfs").sides(), it.optJSONArray("rms_dbfs").sides(), it.optBoolean("simulated"))
    }
}

/** Reads server-sent events until the stream ends or [wanted] says no; a line too long ends it. */
fun readEvents(input: InputStream, wanted: () -> Boolean, event: (String, String) -> Unit) {
    val reader = input.bufferedReader()
    var name = ""
    var data = StringBuilder()
    while (wanted()) {
        val line = reader.readLine() ?: return
        if (line.length > LINE_MAX || data.length > LINE_MAX) return
        when {
            line.isEmpty() -> {
                if (data.isNotEmpty()) event(name, data.toString())
                name = ""
                data = StringBuilder()
            }
            line.startsWith("event:") -> name = line.substring(6).trim()
            line.startsWith("data:") -> data.append(line.substring(5).removePrefix(" "))
        }
    }
}
