// =============================================================================
// SYNWAVE - Machine.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The unit as a computer: how it is reached, what it is linked to and what runs in it. Only what the server says.
package es.electrohobby3d.synwave.model

import org.json.JSONObject

/** Discovery on the local network and pairing of phones, of GET /api/pairing/settings. */
data class Pairing(
    val pairing: Boolean,
    val discovery: Boolean,
    val kept: Boolean,
    val fingerprint: String,
    val discoveryPort: Int,
    val publicPort: Int,
)

fun pairingOf(data: JSONObject): Pairing? = if (!data.has("discovery")) null else Pairing(
    data.optBoolean("pairing"), data.optBoolean("discovery"), data.optBoolean("kept"), data.textOrNull("cert_fingerprint").orEmpty(),
    data.optInt("discovery_port"), data.optInt("public_port"),
)

fun pairingSwitchBody(name: String, on: Boolean): String = JSONObject().put(name, on).toString()

/** A code that pairs one phone once. [text] is what another phone reads, its keys in alphabetical order. */
data class PairingCode(val text: String, val expiresAt: String)

fun pairingCodeOf(data: JSONObject): PairingCode? {
    val code = data.textOrNull("code") ?: return null
    val cert = data.textOrNull("cert_fingerprint").orEmpty()
    val origin = data.textOrNull("origin") ?: return null
    fun quoted(value: String) = JSONObject.quote(value).replace("\\/", "/")
    val text = "synwave-pair:{\"cert\":${quoted(cert)},\"code\":${quoted(code)},\"origin\":${quoted(origin)},\"v\":1}"
    return PairingCode(text, data.optString("expires_at"))
}

data class EdiLink(val channel: Int, val id: String, val kind: String, val packets: Long?)

data class OutputFile(val name: String, val bytes: Long?, val bytesPerSecond: Long?)

data class UnitService(val unit: String, val state: String)

/** GET /api/mux-status: the station service, the EDI destinations, the files written and the computer. */
data class MuxLinks(
    val stationsLink: String,
    val stationsTotal: Int,
    val stationsWithSound: Int,
    val edi: List<EdiLink>,
    val files: List<OutputFile>,
    val memoryFree: Long,
    val memoryTotal: Long,
    val load: Double,
    val cpus: Int,
    val services: List<UnitService>,
)

fun muxLinksOf(data: JSONObject): MuxLinks? {
    val stations = data.optJSONObject("stations") ?: return null
    val host = data.optJSONObject("host")
    return MuxLinks(
        stations.optString("link"), stations.optInt("total"), stations.optInt("with_sound"),
        data.optJSONArray("chains").map { chain ->
            chain.optJSONArray("edi_destinations").map { EdiLink(chain.optInt("channel"), it.optString("id"), it.optString("kind"), it.longOrNull("packets")) }
        }.flatten(),
        data.optJSONArray("outputs").map { OutputFile(it.optString("name"), it.longOrNull("bytes"), it.longOrNull("bytes_per_s")) },
        host?.optLong("memory_free_bytes") ?: 0, host?.optLong("memory_total_bytes") ?: 0, host?.optDouble("load_1m", 0.0) ?: 0.0,
        host?.optInt("cpus") ?: 0,
        data.optJSONArray("services").map { UnitService(it.optString("unit"), it.optString("state")) },
    )
}

fun sizeText(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1e9)
    bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1e6)
    else -> "${Math.round(bytes / 1e3)} kB"
}

/** What GET /api/v1/capabilities says is present. */
data class Capabilities(val services: List<String>, val analyzer: Boolean, val pa: Boolean, val simulated: Boolean)

fun capabilitiesOf(data: JSONObject): Capabilities? = data.optJSONArray("services")?.let { list ->
    Capabilities(
        (0 until list.length()).map { list.optString(it) }, data.optBoolean("analyzer"), data.optBoolean("pa"), data.optBoolean("simulated"),
    )
}

/** The time left without a time reference, and the alarms about clocks. */
private val CLOCK_ALARM = Regex("REFERENCE|HOLDOVER|CLOCK|SYNC|GNSS|PPS")

fun clockAlarms(alarms: List<Alarm>): List<Alarm> = alarms.filter { it.active && CLOCK_ALARM.containsMatchIn(it.code) }

/** Seconds as h:mm:ss. */
fun clockText(seconds: Long): String = "%d:%02d:%02d".format(seconds / 3_600, seconds / 60 % 60, seconds % 60)
