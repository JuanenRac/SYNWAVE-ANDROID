// =============================================================================
// SYNWAVE - DabNetwork.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The network settings of a DAB multiplex (ZeroMQ encoder inputs, live changes and EDI destinations) and the external
// encoder of a station, as SYNWAVE-SERVER reports and takes them. The server and the services check every value again;
// what is checked here only spares a person an order that would be refused. Nothing here transmits.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.network.Command
import org.json.JSONArray
import org.json.JSONObject

const val DESTINATIONS_MAX = 16
const val INPUTS_MAX = 64
const val FEC_MAX = 5

/** [fec] is null for none; [pft] and [fec] only go with UDP. */
data class NetDestination(
    val id: Int,
    val tcp: Boolean = false,
    val address: String = "127.0.0.1",
    val port: Int = 0,
    val pft: Boolean = false,
    val fec: Int? = null,
    val enabled: Boolean = false,
)

/** A ZeroMQ encoder of the DAB chain, one for a sub-channel; [subchannel] below 0 and [port] 0 are not filled in. */
data class NetInput(val subchannel: Int, val address: String = "127.0.0.1", val port: Int = 0)

data class NetSettings(
    val zmqEnabled: Boolean = false,
    val watchMultiplex: Boolean = false,
    /** Of the DAB chain only: each streaming station sets its own. */
    val inputs: List<NetInput> = emptyList(),
    val destinations: List<NetDestination> = emptyList(),
) {
    /** An order that only switches off and takes away: the stations take it even with the function switched off. */
    val turnsOff: Boolean get() = !zmqEnabled && !watchMultiplex && destinations.isEmpty()

    fun toJson(withInputs: Boolean): JSONObject {
        val out = JSONObject().put("zmq_enabled", zmqEnabled).put("watch_multiplex", watchMultiplex)
        if (withInputs) {
            out.put("inputs", JSONArray(inputs.map { JSONObject().put("subchannel", it.subchannel).put("address", it.address).put("port", it.port) }))
        }
        return out.put("destinations", JSONArray(destinations.map {
            val protected = !it.tcp && it.pft
            JSONObject().put("id", it.id).put("kind", if (it.tcp) "tcp" else "udp").put("address", it.address).put("port", it.port)
                .put("pft", protected).put("fec", if (protected && it.fec != null) it.fec else JSONObject.NULL).put("enabled", it.enabled)
        }))
    }

    /** The first number from 1 to 16 that no destination has; null when all are taken. */
    fun freeDestination(): Int? = (1..DESTINATIONS_MAX).firstOrNull { id -> destinations.none { it.id == id } }
}

/** The settings of the object; null when there is none, as with a service that does not report them. */
fun netOf(data: JSONObject?): NetSettings? = data?.let { all ->
    NetSettings(
        all.optBoolean("zmq_enabled"), all.optBoolean("watch_multiplex"),
        all.optJSONArray("inputs").map { NetInput(it.optInt("subchannel", -1), it.optString("address"), it.optInt("port")) },
        all.optJSONArray("destinations").map {
            NetDestination(
                it.optInt("id"), it.optString("kind") == "tcp", it.optString("address"), it.optInt("port"), it.optBoolean("pft"),
                if (it.isNull("fec")) null else it.optInt("fec"), it.optBoolean("enabled"),
            )
        },
    )
}

private val IPV4_PART = Regex("0|[1-9]\\d{0,2}")

/** Four numbers from 0 to 255 without leading zeros, as the server asks. */
fun isIpv4(text: String): Boolean = text.split(".").let { parts -> parts.size == 4 && parts.all { IPV4_PART.matches(it) && it.toInt() <= 255 } }

private fun isPort(port: Int): Boolean = port in 1..65_535

enum class NetProblem { ZMQ, SUBCHANNEL, ADDRESS, PORT, REPEATED, FEC }

/** What is wrong with the settings, as far as this application can tell; null when nothing. */
fun netProblem(net: NetSettings): NetProblem? {
    if (net.inputs.isNotEmpty() && !net.zmqEnabled) return NetProblem.ZMQ
    net.inputs.forEachIndexed { index, input ->
        if (input.subchannel !in 0..63) return NetProblem.SUBCHANNEL
        if (!isIpv4(input.address)) return NetProblem.ADDRESS
        if (!isPort(input.port)) return NetProblem.PORT
        val before = net.inputs.take(index)
        if (before.any { it.subchannel == input.subchannel }) return NetProblem.SUBCHANNEL
        if (before.any { it.port == input.port }) return NetProblem.REPEATED
    }
    net.destinations.forEach { item ->
        if (!isIpv4(item.address)) return NetProblem.ADDRESS
        if (!isPort(item.port)) return NetProblem.PORT
        if (!item.tcp && item.pft && item.fec != null && item.fec !in 0..FEC_MAX) return NetProblem.FEC
    }
    return null
}

// ---- the DAB chain service ----

/** What the server says about handing network settings to the DAB chain. [inUse] is null from a service that does not write them. */
data class ChainNetwork(
    val enabled: Boolean,
    val canApply: Boolean,
    val takesNetwork: Boolean,
    val state: String,
    val detail: String,
    val inUse: NetSettings?,
)

/** From the data of GET /api/v1/dab/multiplex and the `chain` of GET /api/v1/telemetry/dab. */
fun chainNetworkOf(multiplex: JSONObject, telemetry: JSONObject?): ChainNetwork {
    val chain = telemetry?.optJSONObject("chain")
    return ChainNetwork(
        multiplex.optBoolean("enabled"), multiplex.optBoolean("can_apply"), multiplex.optBoolean("takes_network"),
        multiplex.textOrNull("state").orEmpty(), multiplex.textOrNull("detail").orEmpty(),
        // The figures of a link that is not ok are not the settings in use.
        chain?.takeIf { it.optString("link") == "ok" }?.let { netOf(it.optJSONObject("network")) },
    )
}

/** Hands the network settings to the DAB chain; the multiplex in use stays. Only on a person's confirmation. */
fun chainNetworkCommand(net: NetSettings) = Command(
    "/api/v1/dab/multiplex", "multiplex.apply", "multiplex", JSONObject().put("network", net.toJson(withInputs = true)).put("confirm", true),
)

// ---- the external encoder of a station ----

/** How an external encoder can reach the multiplexer. */
val EXTERNAL_KINDS = listOf("zmq", "tcp", "udp")

/** [kind] is empty when the station uses no external encoder. */
data class ExternalEncoder(val kind: String = "", val address: String = "127.0.0.1", val port: Int = 9201) {
    val off: Boolean get() = kind.isEmpty()

    /** As the station takes it; empty for off. */
    fun literal(): String = if (off) "" else "$kind:$address:$port"

    val valid: Boolean get() = off || (kind in EXTERNAL_KINDS && isIpv4(address) && isPort(port))
}

/** "zmq:127.0.0.1:9201" taken apart; anything else reads as off. */
fun externalOf(text: String): ExternalEncoder {
    val parts = text.split(":")
    if (parts.size != 3 || parts[0] !in EXTERNAL_KINDS) return ExternalEncoder()
    val port = parts[2].toIntOrNull() ?: return ExternalEncoder()
    return ExternalEncoder(parts[0], parts[1], port)
}

fun externalName(kind: String): String = when (kind) {
    "zmq" -> "ZeroMQ"
    "tcp" -> "TCP (EDI)"
    "udp" -> "UDP (EDI)"
    else -> kind
}
