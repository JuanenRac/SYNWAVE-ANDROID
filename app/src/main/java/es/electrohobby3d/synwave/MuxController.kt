// =============================================================================
// SYNWAVE - MuxController.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The supervision of the multiplex and the remote control of the multiplexer. An order is sent once, only with the
// switch of this phone on and by who may configure or administer, and is never kept to be sent later.
package es.electrohobby3d.synwave

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import java.util.concurrent.Executor

private const val MUX_CONTROL_ROUTE = "/api/multiplex/control"

class MuxController(api: StationApi, work: Executor) : RemoteController(api, work) {
    /** The switches of this phone; a change that is off is not sent. */
    var allows: (Feature) -> Boolean = { false }

    var supervision by mutableStateOf<MuxSupervision?>(null)
        private set
    var control by mutableStateOf<MuxControl?>(null)
        private set

    /** The multiplex, 1 to 4, whose remote control is shown. */
    var channel by mutableStateOf(1)
        private set

    /** The rate of each output file and the processor of each service, for the small charts. */
    val trail = Trail()
    var rounds by mutableStateOf(0)
        private set

    override fun forget() {
        supervision = null
        control = null
        channel = 1
    }

    fun refreshSupervision() = read("/api/mux-status", lost = { supervision = null }) { answer ->
        val found = muxSupervisionOf(answer.data)
        supervision = found
        found?.files?.forEach { trail.add("file:" + it.name, it.bytesPerSecond?.toDouble()) }
        found?.services?.forEach { trail.add("cpu:" + it.unit, it.cpuPercent) }
        rounds++
    }

    /** The server gives the control only to who may configure or administer, so nobody else asks for it. */
    fun mayLook(): Boolean = may(CONFIGURE) || may(ADMINISTER)

    fun mayOrder(): Boolean = allows(Feature.MUX_CONTROL) && mayLook() && control?.link == "ok" && control?.channel == channel

    fun refreshControl(next: Int = channel) {
        if (next !in 1..4) return
        if (next != channel) control = null
        channel = next
        read("$MUX_CONTROL_ROUTE?channel=$next", quiet = true, lost = { control = null }) {
            val found = muxControlOf(it.data)
            if (found?.channel == channel) control = found
        }
    }

    /** [body] is one of the orders of model/Mux.kt for the channel shown. */
    fun send(body: String?) {
        if (body == null || !mayOrder()) return
        order({ at, _ -> api.station(at.target, at.bearer, MUX_CONTROL_ROUTE, body) }) { refreshControl() }
    }
}
