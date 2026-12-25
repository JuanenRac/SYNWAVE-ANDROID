// =============================================================================
// SYNWAVE - Finding.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Finding the server: the answer to a question broadcast on the local network and the text of a pairing code made by an
// administrator. Neither gives access: signing in is still needed.
package es.electrohobby3d.synwave.model

import org.json.JSONException
import org.json.JSONObject

const val DISCOVERY_PORT = 18546
private const val PAIR_PREFIX = "synwave-pair:"
private val HEX64 = Regex("[0-9a-f]{64}")
private val CODE = Regex("[A-Za-z0-9_-]{4,64}")

/** [cert] is empty when the server does not know its certificate. */
data class Found(val name: String, val address: String, val cert: String)

data class PairText(val origin: String, val cert: String, val code: String)

fun discoveryQuestion(nonce: String): String = JSONObject().put("service", "synwave").put("v", 1).put("discover", nonce).toString()

/** The server behind an answer of [host] to the question [nonce]; null when the datagram is not one. */
fun foundOf(text: String, nonce: String, host: String): Found? = try {
    val json = JSONObject(text)
    val port = json.optInt("port")
    val cert = json.optString("cert")
    if (json.optString("service") != "synwave" || json.optInt("v") != 1 || json.optString("reply") != nonce || port !in 1..65535 ||
        (cert.isNotEmpty() && !HEX64.matches(cert))
    ) null else Found(json.optString("name").take(64), "https://$host:$port", cert)
} catch (_: JSONException) {
    null
}

/** The text of the QR of a pairing code; null when it is not one. Only https is taken. */
fun pairTextOf(typed: String): PairText? {
    val text = typed.trim()
    if (!text.startsWith(PAIR_PREFIX) || text.length > 600) return null
    return try {
        val json = JSONObject(text.removePrefix(PAIR_PREFIX))
        val origin = json.optString("origin")
        val cert = json.optString("cert")
        val code = json.optString("code")
        if (json.optInt("v") != 1 || !origin.startsWith("https://") || parseAddress(origin) == null || !CODE.matches(code) ||
            (cert.isNotEmpty() && !HEX64.matches(cert))
        ) null else PairText(origin, cert, code)
    } catch (_: JSONException) {
        null
    }
}

/** True when what the server answers for the code is what the QR said. */
fun pairAgrees(said: PairText, data: JSONObject): Boolean =
    data.optString("origin") == said.origin && data.optString("cert_fingerprint") == said.cert
