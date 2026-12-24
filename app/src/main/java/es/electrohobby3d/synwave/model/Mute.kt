// =============================================================================
// SYNWAVE - Mute.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONException
import org.json.JSONObject

/**
 * What may be said of the request to mute. Only [CONFIRMED] means that a reading said so. NO_REPORT: none was made, or
 * the server does not track it. NO_TOKEN and REFUSED: the server was not asked, or did not accept the token.
 */
enum class Mute { REQUESTED, CONFIRMED, UNCONFIRMED, NO_REPORT, NO_TOKEN, REFUSED, UNKNOWN }

/**
 * The token typed for reading, in this run of the application. It is kept in memory only: it is never written to the storage of the phone,
 * so it has to be typed again after the application is closed.
 */
object SessionToken {
    @Volatile
    var value: String = ""
}

private val TOKEN = Regex("[!-~]{1,512}")

/** Printable ASCII without spaces; anything else cannot travel in a header and no server gives it. */
fun isToken(text: String): Boolean = TOKEN.matches(text)

/** The state of the request to mute in the answer of `GET /api/v1/transmitter`. */
fun muteOfTransmitter(body: String): Mute = try {
    val json = JSONObject(body)
    val view = if (json.optString("status") == "ok") json.optJSONObject("data") else null
    when {
        view == null -> Mute.UNKNOWN
        !view.has("mute_request") -> Mute.NO_REPORT
        else -> when (view.optJSONObject("mute_request")?.optString("status")) {
            "REQUESTED" -> Mute.REQUESTED
            // A confirmation is not repeated against the RF condition.
            "CONFIRMED" -> if (view.optString("rf_condition") in setOf("MUTED", "FAULT-MUTED")) Mute.CONFIRMED else Mute.UNCONFIRMED
            "UNCONFIRMED" -> Mute.UNCONFIRMED
            else -> Mute.UNKNOWN
        }
    }
} catch (_: JSONException) {
    Mute.UNKNOWN
}
