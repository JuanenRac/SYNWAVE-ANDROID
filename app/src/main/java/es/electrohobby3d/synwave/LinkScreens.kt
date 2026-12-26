// =============================================================================
// SYNWAVE - LinkScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The time reference of the unit and the unit on the network.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay

private const val PERIOD_MS = 3_000L

/** The time reference: what it is, whether it was lost, the time left without it and the alarms about it. */
@Composable
internal fun SyncPage(station: StationController) {
    LaunchedEffect(station) {
        while (true) {
            station.refresh(Data.STATION)
            station.watchAlarms()
            delay(PERIOD_MS)
        }
    }
    station.notice?.let { Text(stringResource(noticeText(it), station.detail), color = MaterialTheme.colorScheme.error) }
    val state = station.station ?: return
    val fresh = station.fresh()
    if (!fresh) Text(stringResource(R.string.data_old), color = MaterialTheme.colorScheme.error)
    if (state.simulated) Text(stringResource(R.string.simulated_data))
    var renewing by remember { mutableStateOf(false) }
    SettingsCard(stringResource(R.string.sync_reference), pageIcon(Page.SYNC)) {
        Text(state.reference ?: stringResource(R.string.not_available))
        if (state.reference != null) {
            Text(if (state.referenceLost) stringResource(R.string.sync_lost_since, state.lostAt) else stringResource(R.string.sync_present))
        }
        if (state.referenceLost) {
            Text("FM: " + (state.holdoverFm?.let(::clockText) ?: "-"))
            Text("DAB: " + (state.holdoverDab?.let(::clockText) ?: "-"))
            if (station.may(ARM)) {
                Button(enabled = fresh && !station.busy, onClick = { renewing = true }) { Text(stringResource(R.string.holdover_renew)) }
            }
        }
    }
    SettingsCard(stringResource(R.string.sync_alarms), pageIcon(Page.ALARMS)) {
        val alarms = clockAlarms(station.alarms)
        if (alarms.isEmpty()) Text(stringResource(R.string.no_alarms))
        alarms.forEach { Text(said("sev", it.severity) + ": " + it.code) }
    }
    if (renewing) {
        Confirm(stringResource(R.string.holdover_renew_confirm), {
            renewing = false
            station.renewHoldover()
        }, { renewing = false })
    }
}

@Composable
private fun linkWords(link: String): String = stringResource(
    when (link) {
        "ok" -> R.string.link_ok
        "off" -> R.string.link_off
        else -> R.string.link_unreachable
    },
)

/** Discovery and pairing, the links of the computer and the way to the EDI reception. */
@Composable
internal fun NetworkPage(console: ConsoleController, onReception: () -> Unit) {
    LaunchedEffect(console) { console.refreshNetwork() }
    RemoteNotice(console)
    OutlinedButton(enabled = !console.busy, onClick = { console.refreshNetwork() }) { Text(stringResource(R.string.refresh)) }
    var asking by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    console.pairing?.let { pairing ->
        val may = console.administrator && featureOn(Feature.PAIRING_SWITCHES) && !console.busy
        SettingsCard(stringResource(R.string.net_phones), pageIcon(Page.APP)) {
            if (!featureOn(Feature.PAIRING_SWITCHES)) Text(stringResource(R.string.changes_off), style = MaterialTheme.typography.bodySmall)
            SwitchRow(stringResource(R.string.net_discovery), "", pairing.discovery, may) { asking = "discovery" to it }
            SwitchRow(stringResource(R.string.net_pairing), "", pairing.pairing, may) { asking = "pairing" to it }
            Text(stringResource(R.string.net_ports, pairing.discoveryPort, pairing.publicPort))
            Text(stringResource(R.string.fingerprint) + ": " + pairing.fingerprint.ifEmpty { "-" })
            if (!pairing.kept) Text(stringResource(R.string.net_not_kept), style = MaterialTheme.typography.bodySmall)
            if (pairing.pairing) {
                Button(enabled = may, onClick = { console.makePairingCode() }) { Text(stringResource(R.string.net_make_code)) }
                console.code?.let {
                    Text(stringResource(R.string.net_code_note, it.expiresAt), style = MaterialTheme.typography.bodySmall)
                    SelectionContainer { Text(it.text) }
                }
            }
        }
    }
    console.links?.let { links ->
        SettingsCard(stringResource(R.string.net_links), pageIcon(Page.NETWORK)) {
            Text(
                stringResource(R.string.net_station_service) + ": " + linkWords(links.stationsLink) +
                    if (links.stationsLink == "ok") " · " + stringResource(R.string.net_with_sound, links.stationsWithSound, links.stationsTotal) else "",
            )
            console.mqttConnected?.let { Text("MQTT: " + stringResource(if (it) R.string.connected else R.string.not_connected)) }
            Text(stringResource(R.string.net_computer, sizeText(links.memoryFree), sizeText(links.memoryTotal), links.load.toString(), links.cpus))
            links.edi.forEach { edi ->
                Text("EDI DAB ${edi.channel} · ${edi.id} (${edi.kind})" + (edi.packets?.let { " · $it" } ?: ""))
            }
            links.files.forEach { file ->
                Text(file.name + ": " + (file.bytes?.let(::sizeText) ?: "-") + (file.bytesPerSecond?.let { " · " + sizeText(it) + "/s" } ?: ""))
            }
        }
    }
    OutlinedButton(onClick = onReception) { Text(stringResource(R.string.page_reception)) }
    asking?.let { (name, on) ->
        val what = stringResource(if (name == "discovery") R.string.net_discovery else R.string.net_pairing)
        Confirm(stringResource(if (on) R.string.net_ask_on else R.string.net_ask_off, what), {
            asking = null
            console.switchPairing(name, on)
        }, { asking = null })
    }
}
