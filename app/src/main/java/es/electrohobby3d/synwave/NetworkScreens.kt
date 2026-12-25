// =============================================================================
// SYNWAVE - NetworkScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The network settings of a DAB multiplex (of the streaming stations and of the DAB chain) and the external encoder of a
// station. A draft is changed here, sent whole only once confirmed, and the server decides. Software only: nothing here
// transmits.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** What is being changed. */
internal sealed interface Draft {
    data class Network(val chain: Boolean, val net: NetSettings) : Draft

    data class External(val id: Int, val name: String, val encoder: ExternalEncoder) : Draft

    data class Coding(val station: StreamStation, val encoders: Encoders, val encoder: String, val psyModel: String, val language: Int?) : Draft
}

internal class Drafts {
    var open by mutableStateOf<Draft?>(null)
}

internal val LocalDrafts = compositionLocalOf<Drafts> { error("no drafts") }

/** The open editor, when there is one: true then, and the page shows nothing else. */
@Composable
internal fun NetworkEditors(controller: StationController): Boolean {
    val drafts = LocalDrafts.current
    when (val draft = drafts.open) {
        null -> return false
        is Draft.Network -> NetworkEditor(controller, draft, { drafts.open = it }, { drafts.open = null })
        is Draft.External -> ExternalEditor(controller, draft, { drafts.open = it }, { drafts.open = null })
        is Draft.Coding -> CodingEditor(controller, draft, { drafts.open = it }, { drafts.open = null })
    }
    return true
}

@Composable
private fun onOff(on: Boolean): String = stringResource(if (on) R.string.net_on else R.string.net_off)

@Composable
private fun Said(text: String) {
    Text(text, modifier = Modifier.fillMaxWidth())
}

private fun destinationLine(item: NetDestination): String {
    val protection = if (!item.tcp && item.pft) "  PFT" + (item.fec?.let { "  FEC $it" } ?: "") else ""
    return (if (item.tcp) "TCP " else "UDP ") + item.address + ":" + item.port + protection
}

/** What is in use, as a few lines. */
@Composable
private fun Summary(net: NetSettings) {
    Line(R.string.net_zmq, onOff(net.zmqEnabled))
    Line(R.string.net_watch, onOff(net.watchMultiplex))
    net.inputs.forEach { Said(stringResource(R.string.net_subchannel) + " ${it.subchannel}: ZeroMQ ${it.address}:${it.port}") }
    net.destinations.forEach { Said(stringResource(R.string.net_destination, it.id) + ": " + destinationLine(it) + " · " + onOff(it.enabled)) }
}

/** The network of the multiplex of the streaming stations, with its button when the phone may change it. */
@Composable
internal fun StationNetworkCard(controller: StationController, view: StationsView) {
    val net = view.report?.network ?: return
    val drafts = LocalDrafts.current
    Panel(stringResource(R.string.net_station_title)) {
        Summary(net)
        if (controller.allows(Feature.STATION_NETWORK)) {
            if (controller.mayChangeStations()) {
                OutlinedButton(
                    enabled = controller.stationsFresh() && !controller.busy,
                    onClick = { drafts.open = Draft.Network(false, net.copy(inputs = emptyList())) },
                ) { Text(stringResource(R.string.net_edit)) }
            } else {
                Said(stringResource(R.string.no_configure))
            }
        }
    }
}

/** The network of the DAB chain: shown when the server is set up for it. */
@Composable
internal fun ChainCard(controller: StationController) {
    val chain = controller.chain ?: return
    if (!chain.enabled) {
        if (controller.allows(Feature.CHAIN_NETWORK)) Said(stringResource(R.string.net_not_set))
        return
    }
    val drafts = LocalDrafts.current
    Panel(stringResource(R.string.net_chain_title)) {
        if (!controller.chainFresh()) Text(stringResource(R.string.data_old), color = MaterialTheme.colorScheme.error)
        val inUse = chain.inUse
        if (inUse == null) Said(stringResource(R.string.net_not_reported)) else Summary(inUse)
        val became = when (chain.state) {
            "pending", "applying" -> R.string.net_s_applying
            "applied" -> R.string.net_s_applied
            "rejected" -> R.string.net_s_rejected
            "rolled_back" -> R.string.net_s_rolled_back
            "no_answer" -> R.string.net_s_no_answer
            else -> null
        }
        became?.let { Said(stringResource(it) + if (chain.detail.isEmpty()) "" else " (${chain.detail})") }
        if (!controller.allows(Feature.CHAIN_NETWORK)) return@Panel
        val why = when {
            !controller.may(CONFIGURE) -> R.string.no_configure
            !chain.takesNetwork -> R.string.net_not_taken
            !chain.canApply -> R.string.net_not_ready
            else -> null
        }
        if (why != null) {
            Said(stringResource(why))
        } else if (inUse != null) {
            OutlinedButton(
                enabled = controller.canChangeChain() && controller.fresh() && !controller.busy,
                onClick = { drafts.open = Draft.Network(true, inUse) },
            ) { Text(stringResource(R.string.net_edit)) }
        }
    }
}

/** The button of a station that opens its external encoder. */
@Composable
internal fun ExternalButton(controller: StationController, view: StationsView, station: StreamStation) {
    val report = view.report ?: return
    if (!controller.allows(Feature.EXTERNAL_ENCODER) || !controller.mayChangeStations() || !view.mayEdit) return
    val external = externalOf(station.externalEncoder)
    if (report.externalInputs.isEmpty() && external.off) return
    val drafts = LocalDrafts.current
    TextButton(
        enabled = controller.stationsFresh() && !controller.busy,
        onClick = { drafts.open = Draft.External(station.id, station.name, external) },
    ) { Text(stringResource(R.string.ext_edit)) }
}

private fun problemWords(problem: NetProblem): Int = when (problem) {
    NetProblem.ZMQ -> R.string.net_e_zmq
    NetProblem.SUBCHANNEL -> R.string.net_e_subchannel
    NetProblem.ADDRESS -> R.string.net_e_address
    NetProblem.PORT -> R.string.net_e_port
    NetProblem.REPEATED -> R.string.net_e_repeated
    NetProblem.FEC -> R.string.net_e_fec
}

/** A number as typed: nothing for one not filled in. */
private fun typed(number: Int, empty: Int): String = if (number == empty) "" else number.toString()

private fun number(text: String, empty: Int): Int = text.filter(Char::isDigit).take(5).toIntOrNull() ?: empty

@Composable
private fun NetworkEditor(controller: StationController, draft: Draft.Network, onChange: (Draft) -> Unit, onClose: () -> Unit) {
    val net = draft.net
    fun set(changed: NetSettings) = onChange(draft.copy(net = changed))
    var asking by remember { mutableStateOf(false) }
    Heading(if (draft.chain) R.string.net_chain_title else R.string.net_station_title)
    Said(stringResource(R.string.net_note))
    val problem = netProblem(net)
    problem?.let { Text(stringResource(problemWords(it)), color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth()) }
    val refused = !draft.chain && controller.stations?.mayNetwork == false && !net.turnsOff
    if (refused) Text(stringResource(R.string.net_server_off), color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth())
    SwitchRow(stringResource(R.string.net_zmq), "", net.zmqEnabled, true) { set(net.copy(zmqEnabled = it)) }
    SwitchRow(stringResource(R.string.net_watch), "", net.watchMultiplex, true) { set(net.copy(watchMultiplex = it)) }
    if (draft.chain) {
        Heading(R.string.net_inputs)
        net.inputs.forEachIndexed { index, input ->
            fun put(changed: NetInput) = set(net.copy(inputs = net.inputs.mapIndexed { at, old -> if (at == index) changed else old }))
            PlainField(typed(input.subchannel, -1), { put(input.copy(subchannel = number(it, -1))) }, stringResource(R.string.net_subchannel))
            PlainField(input.address, { put(input.copy(address = it.trim().take(15))) }, stringResource(R.string.net_address))
            PlainField(typed(input.port, 0), { put(input.copy(port = number(it, 0))) }, stringResource(R.string.net_port))
            TextButton(onClick = { set(net.copy(inputs = net.inputs.filterIndexed { at, _ -> at != index })) }) { Text(stringResource(R.string.remove)) }
            HorizontalDivider()
        }
        if (net.inputs.size < INPUTS_MAX) {
            TextButton(onClick = {
                val next = (0..63).firstOrNull { id -> net.inputs.none { it.subchannel == id } } ?: -1
                set(net.copy(inputs = net.inputs + NetInput(next)))
            }) { Text(stringResource(R.string.net_add_input)) }
        }
    }
    Heading(R.string.net_dests)
    net.destinations.forEachIndexed { index, item ->
        fun put(changed: NetDestination) = set(net.copy(destinations = net.destinations.mapIndexed { at, old -> if (at == index) changed else old }))
        Said(stringResource(R.string.net_destination, item.id))
        TextButton(onClick = { put(item.copy(tcp = !item.tcp, pft = false, fec = null)) }) {
            Text(stringResource(R.string.net_protocol) + ": " + if (item.tcp) "TCP" else "UDP")
        }
        PlainField(item.address, { put(item.copy(address = it.trim().take(15))) }, stringResource(R.string.net_address))
        PlainField(typed(item.port, 0), { put(item.copy(port = number(it, 0))) }, stringResource(R.string.net_port))
        if (!item.tcp) {
            SwitchRow(stringResource(R.string.net_pft), "", item.pft, true) { put(item.copy(pft = it, fec = null)) }
            if (item.pft) {
                TextButton(onClick = {
                    val fec = item.fec
                    put(item.copy(fec = if (fec == null) 0 else if (fec >= FEC_MAX) null else fec + 1))
                }) {
                    Text(stringResource(R.string.net_fec) + ": " + (item.fec?.toString() ?: stringResource(R.string.net_none)))
                }
            }
        }
        SwitchRow(stringResource(R.string.net_on), "", item.enabled, true) { put(item.copy(enabled = it)) }
        TextButton(onClick = { set(net.copy(destinations = net.destinations.filterIndexed { at, _ -> at != index })) }) {
            Text(stringResource(R.string.remove))
        }
        HorizontalDivider()
    }
    net.freeDestination()?.let { free ->
        TextButton(onClick = { set(net.copy(destinations = net.destinations + NetDestination(free, port = 12_000 + free))) }) {
            Text(stringResource(R.string.net_add_destination))
        }
    }
    val ready = !controller.busy && if (draft.chain) controller.canChangeChain() && controller.fresh() else controller.stationsFresh()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = ready && problem == null && !refused, onClick = { asking = true }) { Text(stringResource(R.string.save)) }
        TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) }
    }
    if (asking) {
        Confirm(stringResource(if (draft.chain) R.string.net_confirm_chain else R.string.net_confirm_station), {
            asking = false
            if (draft.chain) controller.saveChainNetwork(net) else controller.saveStationNetwork(net)
            onClose()
        }, { asking = false })
    }
}

@Composable
private fun ExternalEditor(controller: StationController, draft: Draft.External, onChange: (Draft) -> Unit, onClose: () -> Unit) {
    val external = draft.encoder
    fun set(changed: ExternalEncoder) = onChange(draft.copy(encoder = changed))
    var asking by remember { mutableStateOf(false) }
    val kinds = listOf("") + (controller.stations?.report?.externalInputs ?: emptyList())
    Heading(stringResource(R.string.ext_title) + " · " + draft.name)
    Said(stringResource(R.string.ext_note))
    TextButton(onClick = { set(external.copy(kind = kinds[(kinds.indexOf(external.kind) + 1) % kinds.size])) }) {
        Text(stringResource(R.string.net_protocol) + ": " + if (external.off) stringResource(R.string.net_off) else externalName(external.kind))
    }
    if (!external.off) {
        PlainField(external.address, { set(external.copy(address = it.trim().take(15))) }, stringResource(R.string.net_address))
        PlainField(typed(external.port, 0), { set(external.copy(port = number(it, 0))) }, stringResource(R.string.net_port))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = external.valid && !controller.busy && controller.stationsFresh(), onClick = { asking = true }) {
            Text(stringResource(R.string.save))
        }
        TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) }
    }
    if (asking) {
        Confirm(stringResource(R.string.ext_confirm, draft.name), {
            asking = false
            controller.saveExternal(draft.id, external)
            onClose()
        }, { asking = false })
    }
}
