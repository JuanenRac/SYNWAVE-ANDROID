// =============================================================================
// SYNWAVE - Air.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Arm, go on air and stop, as SYNWAVE-SERVER offers them. Nothing here talks to the network.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONObject

/** How an order goes. Only [CONFIRMED] means that a later reading of the unit said so. */
enum class Phase { REQUESTED, CONFIRMED, UNCONFIRMED, REFUSED }

enum class OrderKind { ARM, ACTIVATE }

enum class Destination { LOAD, ANTENNA }

data class AirOrder(val kind: OrderKind, val phase: Phase, val detail: String = "")

/** An arming in force and what a person confirms to go on air. */
data class Arming(
    val id: String,
    val digest: String,
    val destination: String,
    val warnings: List<String>,
    val expiresAt: String,
)

/** The transmitter as the broadcast page shows it; [state] is the canonical state. */
data class Air(
    val state: String = "",
    val order: AirOrder? = null,
    val stop: Phase? = null,
    val arming: Arming? = null,
    val bootId: String = "",
) {
    /** True when there is something to stop, so the button stays at hand on every page. */
    val live: Boolean get() = state == ARMED_MUTED || state == TX_ON_AIR || order?.phase == Phase.REQUESTED
}

const val DISARMED_READY = "DISARMED_READY"
const val ARMED_MUTED = "ARMED_MUTED"
const val TX_ON_AIR = "TX_ACTIVE"

/** [transmitter] is the view of the server; a confirmation that the state no longer shows is not repeated. */
fun airOf(transmitter: JSONObject, bootId: String): Air {
    val state = transmitter.optString("canonical_state")
    val order = transmitter.optJSONObject("tx_request")?.let {
        val kind = if (it.optString("kind") == "activate") OrderKind.ACTIVATE else OrderKind.ARM
        val holds = state == TX_ON_AIR || (kind == OrderKind.ARM && state == ARMED_MUTED)
        val phase = when (it.optString("status")) {
            "REQUESTED" -> Phase.REQUESTED
            "CONFIRMED" -> if (holds) Phase.CONFIRMED else Phase.UNCONFIRMED
            "REFUSED" -> Phase.REFUSED
            else -> Phase.UNCONFIRMED
        }
        AirOrder(kind, phase, it.textOrNull("detail").orEmpty())
    }
    val stop = when (muteOf(transmitter)) {
        Mute.REQUESTED -> Phase.REQUESTED
        Mute.CONFIRMED -> Phase.CONFIRMED
        Mute.UNCONFIRMED, Mute.UNKNOWN -> Phase.UNCONFIRMED
        else -> null
    }
    val arming = transmitter.optJSONObject("arm")?.takeIf { state == ARMED_MUTED }?.let { arm ->
        val summary = arm.optJSONObject("summary") ?: return@let null
        val warnings = summary.optJSONArray("warnings")
        Arming(
            arm.optString("arm_id"), arm.optString("summary_digest"), summary.optString("destination"),
            (0 until (warnings?.length() ?: 0)).map { warnings!!.optString(it) }, arm.optString("expires_at"),
        ).takeIf { it.id.isNotEmpty() && it.digest.isNotEmpty() && it.destination.isNotEmpty() }
    }
    return Air(state, order, stop, arming, bootId)
}

fun armCommand(generation: Long, bootId: String, destination: Destination) = Command(
    "/api/v1/transmitter/arm-request", "transmitter.arm", "transmitter",
    JSONObject().put("config_generation", generation).put("boot_id", bootId).put("destination", destination.name),
)

fun activateCommand(arming: Arming) = Command(
    "/api/v1/transmitter/activate-request", "transmitter.activate", "transmitter",
    JSONObject().put("arm_id", arming.id).put("summary_digest", arming.digest),
)

fun stopCommand() = Command("/api/v1/transmitter/stop", "transmitter.stop", "transmitter")
