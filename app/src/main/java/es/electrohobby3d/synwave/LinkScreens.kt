// =============================================================================
// SYNWAVE - LinkScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The time reference of the unit and the unit on the network.
package es.electrohobby3d.synwave

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Description
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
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
    var renewing by remember { mutableStateOf(false) }
    SettingsCard(stringResource(R.string.sync_reference), pageIcon(Page.SYNC)) {
        val tone = when {
            state.reference == null || !fresh -> Tone.IDLE
            state.referenceLost -> Tone.BAD
            else -> Tone.GOOD
        }
        StateTile(Icons.Filled.AccessTime, state.reference ?: stringResource(R.string.not_available), when {
            state.reference == null -> "-"
            state.referenceLost -> stringResource(R.string.sync_lost_since, state.lostAt)
            else -> stringResource(R.string.sync_present)
        }, tone, Modifier.fillMaxWidth())
        if (state.referenceLost) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (unitHas("fm")) StateTile(Icons.Filled.Radio, "FM", state.holdoverFm?.let(::clockText) ?: "-", Tone.WARN, Modifier.weight(1f))
                if (unitHas("dab")) StateTile(Icons.Filled.Hub, "DAB", state.holdoverDab?.let(::clockText) ?: "-", Tone.WARN, Modifier.weight(1f))
            }
            if (station.may(ARM)) {
                Button(enabled = fresh && !station.busy, onClick = { renewing = true }) { Text(stringResource(R.string.holdover_renew)) }
            }
        }
    }
    SettingsCard(stringResource(R.string.sync_alarms), pageIcon(Page.ALARMS)) {
        val alarms = clockAlarms(station.alarms)
        if (alarms.isEmpty()) Text(stringResource(R.string.no_alarms))
        alarms.forEach {
            val tone = severityTone(it.severity)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(toneIcon(tone), contentDescription = null, tint = toneColour(tone), modifier = Modifier.size(20.dp))
                Text(said("sev", it.severity) + ": " + it.code)
            }
        }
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
            StateTile(
                Icons.Filled.Radio, stringResource(R.string.net_station_service),
                linkWords(links.stationsLink) +
                    if (links.stationsLink == "ok") " · " + stringResource(R.string.net_with_sound, links.stationsWithSound, links.stationsTotal) else "",
                when (links.stationsLink) {
                    "ok" -> Tone.GOOD
                    "off" -> Tone.IDLE
                    else -> Tone.BAD
                },
                Modifier.fillMaxWidth(),
            )
            console.mqttConnected?.let {
                StateTile(Icons.Filled.Cloud, "MQTT", stringResource(if (it) R.string.connected else R.string.not_connected),
                    if (it) Tone.GOOD else Tone.BAD, Modifier.fillMaxWidth())
            }
            fractionOf((links.memoryTotal - links.memoryFree).toDouble(), links.memoryTotal.toDouble())?.let { used ->
                RingGauge(used, "${(used * 100).toInt()} %", stringResource(R.string.vis_memory_used), if (used >= 0.9f) Tone.WARN else Tone.IDLE, Modifier.fillMaxWidth())
            }
            Text(stringResource(R.string.net_computer, sizeText(links.memoryFree), sizeText(links.memoryTotal), links.load.toString(), links.cpus))
            links.edi.forEach { edi ->
                Line("EDI DAB ${edi.channel} · ${edi.id} (${edi.kind})", edi.packets?.toString() ?: "-")
            }
            links.files.forEach { file ->
                Line(file.name, (file.bytes?.let(::sizeText) ?: "-") + (file.bytesPerSecond?.let { " · " + sizeText(it) + "/s" } ?: ""))
            }
        }
    }
    if (unitHas("eti_edi")) {
        OutlinedButton(onClick = onReception) {
            Icon(pageIcon(Page.RECEPTION), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(" " + stringResource(R.string.page_reception))
        }
    }
    asking?.let { (name, on) ->
        val what = stringResource(if (name == "discovery") R.string.net_discovery else R.string.net_pairing)
        Confirm(stringResource(if (on) R.string.net_ask_on else R.string.net_ask_off, what), {
            asking = null
            console.switchPairing(name, on)
        }, { asking = null })
    }
}
