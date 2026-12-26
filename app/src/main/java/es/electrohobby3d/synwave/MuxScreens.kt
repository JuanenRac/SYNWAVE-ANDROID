// =============================================================================
// SYNWAVE - MuxScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The multiplex as it runs, drawn: the path from the stations to the files, a level meter for each station and
// sub-channel, the services of the computer and, for who may, the remote control of the multiplexer. Every order asks
// first. Nothing here transmits.
package es.electrohobby3d.synwave

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.electrohobby3d.synwave.model.*
import kotlinx.coroutines.delay
import java.util.Locale

private const val SUPERVISION_MS = 3_000L

/** One level meter: the side, the bar on -60 to 0 dBFS and the figure; dark without a reading. */
@Composable
private fun LevelBar(side: String, dbfs: Double?) {
    val words = if (dbfs == null) stringResource(R.string.not_available) else String.format(Locale.getDefault(), "%.1f dBFS", dbfs)
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "$side $words" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(side, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(14.dp))
        Box(Modifier.weight(1f)) { FillBar(rmsFill(dbfs), rmsTone(dbfs)) }
        Text(words, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(78.dp))
    }
}

@Composable
private fun Meters(sound: MuxSound) {
    LevelBar("L", sound.left)
    LevelBar("R", sound.right)
}

private fun soundTone(sound: Boolean?): Tone = when (sound) {
    true -> Tone.GOOD
    false -> Tone.BAD
    null -> Tone.IDLE
}

@Composable
private fun soundWords(sound: Boolean?): String = stringResource(
    when (sound) {
        true -> R.string.mux_with_sound
        false -> R.string.mux_no_sound
        null -> R.string.mux_sound_unknown
    },
)

@Composable
private fun serviceWords(state: String): String = stringResource(
    when (state) {
        "running" -> R.string.mux_running
        "not_running" -> R.string.mux_not_running
        else -> R.string.state_unknown
    },
)

@Composable
private fun linkState(link: String): String = stringResource(
    when (link) {
        "ok" -> R.string.link_ok
        "off" -> R.string.link_off
        "not_authorised" -> R.string.mux_not_authorised
        else -> R.string.link_unreachable
    },
)

private fun linkTone(link: String): Tone = when (link) {
    "ok" -> Tone.GOOD
    "off" -> Tone.IDLE
    else -> Tone.BAD
}

/** The way of the sound: stations, multiplex and what is written or sent. */
@Composable
private fun Diagram(view: MuxSupervision) {
    val chainTone = if (view.chains.isEmpty()) Tone.IDLE else worstOf(view.chains.map { if (it.alarms.isNotEmpty()) Tone.WARN else linkTone(it.link) })
    val written = view.files.filter { it.bytes != null }
    val destinations = view.chains.flatMap { it.destinations }
    SignalPath(
        listOf(
            PathBlock(
                Icons.Filled.Radio, stringResource(R.string.mux_stations), "${view.stationsWithSound} / ${view.stationsTotal}",
                when {
                    view.stationsLink != "ok" -> linkTone(view.stationsLink)
                    view.stationsTotal == 0 -> Tone.IDLE
                    view.stationsWithSound < view.stationsTotal -> Tone.WARN
                    else -> Tone.GOOD
                },
                listOf(linkState(view.stationsLink)) + view.stations.map { it.name + ": " + soundWords(it.sound.sound) },
                view.stationsWithSound > 0,
            ),
            PathBlock(
                Icons.Filled.Hub, stringResource(R.string.mux_multiplex),
                view.chains.mapNotNull { it.ensemble }.joinToString(" · ").ifEmpty { stringResource(R.string.not_available) },
                chainTone,
                view.chains.map { "DAB ${it.channel}: " + linkState(it.link) + " " + it.state },
                view.chains.any { it.link == "ok" && it.withSound > 0 },
            ),
            PathBlock(
                Icons.Filled.Lan, "ETI · EDI",
                stringResource(R.string.mux_files_count, written.size, destinations.size),
                if (written.isEmpty() && destinations.isEmpty()) Tone.IDLE else Tone.GOOD,
                view.files.map { it.name + ": " + (it.bytes?.let(::sizeText) ?: "-") } + destinations.map { "EDI ${it.id} (${it.kind})" },
            ),
        ),
    )
}

@Composable
private fun Supervision(mux: MuxController) {
    val view = mux.supervision ?: return
    Diagram(view)
    if (view.stations.isNotEmpty()) Heading(R.string.mux_stations)
    if (view.stationsLink != "ok") {
        StateTile(Icons.Filled.Radio, stringResource(R.string.net_station_service), linkState(view.stationsLink), linkTone(view.stationsLink), Modifier.fillMaxWidth())
    }
    view.stations.forEach { station ->
        val tone = if (!station.enabled) Tone.IDLE else if (station.alarms.isNotEmpty()) Tone.WARN else soundTone(station.sound.sound)
        Panel(station.name.ifEmpty { "#${station.id ?: ""}" }, Icons.Filled.Radio, tone) {
            Line(R.string.stations_source, sourceWords(station.onAir) + (station.bitrateKbps?.let { " · ${it.toInt()} kbit/s" } ?: ""))
            Line(R.string.mux_sound, soundWords(station.sound.sound))
            Meters(station.sound)
            station.alarms.forEach { Text(alarmWords(it), color = MaterialTheme.colorScheme.error) }
        }
    }
    view.chains.forEach { chain ->
        Panel("DAB ${chain.channel}" + (chain.ensemble?.let { " · $it" } ?: ""), Icons.Filled.Hub, if (chain.alarms.isEmpty()) linkTone(chain.link) else Tone.WARN) {
            Line(R.string.mux_link, linkState(chain.link) + if (chain.state.isEmpty()) "" else " · ${chain.state}")
            Line(R.string.frames, chain.frames?.toString() ?: "-")
            Line(R.string.mux_with_sound, "${chain.withSound} / ${chain.total}")
            if (chain.reconfiguring == true) Text(stringResource(R.string.mux_reconfiguring))
            chain.reconfigurations?.let { Line(R.string.mux_reconfigurations, it.toString()) }
            chain.alarms.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
            chain.subchannels.forEach { sub ->
                Text(
                    stringResource(R.string.mux_subchannel, sub.id?.toString() ?: "-") + (sub.bitrateKbps?.let { " · ${it.toInt()} kbit/s" } ?: ""),
                    style = MaterialTheme.typography.labelLarge,
                )
                Meters(sub.sound)
            }
            chain.destinations.forEach {
                Line("EDI ${it.id} (${it.kind})", (it.packets?.toString() ?: "-") + " · " + connectedWords(it.connected))
            }
        }
    }
    if (view.files.isNotEmpty()) Heading(R.string.mux_files)
    view.files.forEach { file ->
        Panel(file.name, Icons.Filled.Description, if (file.bytes == null) Tone.WARN else Tone.IDLE) {
            Line(file.kind.uppercase(Locale.ROOT), (file.bytes?.let(::sizeText) ?: "-") + (file.bytesPerSecond?.let { " · " + sizeText(it) + "/s" } ?: ""))
            file.ageMs?.let { Line(R.string.mux_written_ago, clockText(it / 1000)) }
            if (mux.rounds > 0) Sparkline(mux.trail.of("file:" + file.name), stringResource(R.string.vis_since_open))
        }
    }
    if (view.services.isNotEmpty()) Heading(R.string.mux_services)
    Pairs(view.services) { service, place ->
        val name = service.unit.removeSuffix(".service")
        val figures = listOfNotNull(service.memoryBytes?.let(::sizeText), service.cpuPercent?.let { String.format(Locale.getDefault(), "CPU %.1f %%", it) })
        StateTile(Icons.Filled.Memory, name, (listOf(serviceWords(service.state)) + figures).joinToString(" · "), serviceTone(service.state), place)
    }
    view.services.filter { it.cpuPercent != null }.forEach {
        Text(it.unit.removeSuffix(".service"), style = MaterialTheme.typography.labelMedium)
        Sparkline(mux.trail.of("cpu:" + it.unit), it.unit + " " + stringResource(R.string.vis_since_open))
    }
    fractionOf((view.memoryTotal - view.memoryFree).toDouble(), view.memoryTotal.toDouble())?.let { used ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            RingGauge(used, "${(used * 100).toInt()} %", stringResource(R.string.vis_memory_used), if (used >= 0.9f) Tone.WARN else Tone.IDLE)
            val load = fractionOf(view.load, view.cpus.toDouble())
            RingGauge(load, String.format(Locale.getDefault(), "%.2f", view.load), stringResource(R.string.mux_load, view.cpus), if ((load ?: 0f) >= 0.9f) Tone.WARN else Tone.IDLE)
        }
    }
}

@Composable
private fun connectedWords(connected: Boolean?): String = when (connected) {
    true -> stringResource(R.string.connected)
    false -> stringResource(R.string.not_connected)
    null -> "-"
}

@Composable
private fun announcementWords(type: String): String = stringResource(
    when (type) {
        "alarm" -> R.string.mux_an_alarm
        "traffic" -> R.string.an_road_traffic
        "transport" -> R.string.an_transport
        "warning" -> R.string.sev_warning
        "news" -> R.string.an_news
        "weather" -> R.string.an_weather
        "event" -> R.string.an_event
        "special" -> R.string.an_special_event
        "programme" -> R.string.an_programme_information
        "sport" -> R.string.an_sport
        else -> R.string.an_financial
    },
)

/** An order waiting for its yes. */
private class Ask(val question: String, val body: String)

@Composable
private fun IconWords(icon: ImageVector, words: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick, enabled = enabled) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(" $words")
    }
}

private enum class Renaming { ENSEMBLE, SERVICE }

@Composable
private fun LabelFields(free: Boolean, onSend: (label: String, short: String) -> Unit) {
    var label by rememberSaveable { mutableStateOf("") }
    var short by rememberSaveable { mutableStateOf("") }
    PlainField(label, { label = it.take(MUX_LABEL_MAX) }, stringResource(R.string.mux_label))
    PlainField(short, { short = it.take(MUX_SHORT_MAX) }, stringResource(R.string.mux_short_label))
    Button(enabled = free && muxLabel(label) && (short.isEmpty() || muxLabel(short, MUX_SHORT_MAX)), onClick = { onSend(label, short) }) {
        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(" " + stringResource(R.string.mux_rename))
    }
}

@Composable
private fun Control(mux: MuxController) {
    if (!featureOn(Feature.MUX_CONTROL)) {
        Panel(stringResource(R.string.mux_control), Icons.Filled.SwapHoriz) { Text(stringResource(R.string.changes_off), style = MaterialTheme.typography.bodySmall) }
        return
    }
    if (!mux.mayLook()) return
    LaunchedEffect(mux) { mux.refreshControl() }
    Heading(R.string.mux_control)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..4).forEach { number ->
            FilterChip(mux.channel == number, { mux.refreshControl(number) }, { Text("DAB $number") })
        }
        IconWords(Icons.Filled.Refresh, stringResource(R.string.refresh), !mux.busy) { mux.refreshControl() }
    }
    val control = mux.control ?: return
    if (control.link != "ok") {
        StateTile(Icons.Filled.Hub, stringResource(R.string.mux_link), linkState(control.link), linkTone(control.link), Modifier.fillMaxWidth())
        Text(stringResource(R.string.mux_control_off_how), style = MaterialTheme.typography.bodySmall)
        return
    }
    val channel = control.channel
    val free = !mux.busy && mux.mayOrder()
    var asking by remember(channel) { mutableStateOf<Ask?>(null) }
    var renaming by remember(channel) { mutableStateOf<Pair<Renaming, String>?>(null) }
    var typing by remember(channel) { mutableStateOf<String?>(null) }
    fun ask(question: String, body: String?) {
        if (body != null) asking = Ask(question, body)
    }

    val questionRename = stringResource(R.string.mux_ask_rename)
    val questionType = stringResource(R.string.mux_ask_type)
    val questionInput = stringResource(R.string.mux_ask_input)
    val questionDestination = stringResource(R.string.mux_ask_destination)
    val questionReload = stringResource(R.string.mux_ask_reload)
    val questionReconfigure = stringResource(R.string.mux_ask_reconfigure)
    val questionAnnounce = stringResource(R.string.mux_ask_announce)
    val on = stringResource(R.string.mux_on)
    val off = stringResource(R.string.mux_off)

    Panel(control.ensemble ?: stringResource(R.string.mux_multiplex), Icons.Filled.Hub, if (control.refused != null) Tone.WARN else Tone.IDLE) {
        control.mode?.let { Line(R.string.mux_mode, it.toString()) }
        if (control.reconfiguring == true) Text(stringResource(R.string.mux_reconfiguring))
        control.reconfigurations?.let { Line(R.string.mux_reconfigurations, it.toString()) }
        control.updates?.let { Line(R.string.mux_updates, it.toString()) }
        control.refused?.let { Text(stringResource(R.string.mux_refused, it), color = MaterialTheme.colorScheme.error) }
        IconWords(Icons.Filled.Edit, stringResource(R.string.mux_rename), free) { renaming = Renaming.ENSEMBLE to "" }
        if (renaming?.first == Renaming.ENSEMBLE) {
            LabelFields(free) { label, short -> ask("$questionRename $label", muxLabelBody(channel, null, label, short)) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconWords(Icons.Filled.Refresh, stringResource(R.string.mux_reload), free) { ask(questionReload, muxWholeBody(channel, false)) }
            IconWords(Icons.Filled.SwapHoriz, stringResource(R.string.mux_reconfigure), free) { ask(questionReconfigure, muxWholeBody(channel, true)) }
        }
    }

    control.services.forEach { service ->
        Panel(service.label.ifEmpty { service.sidHex }, Icons.Filled.Radio) {
            Line("SId", service.sidHex)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconWords(Icons.Filled.Edit, stringResource(R.string.mux_rename), free) { renaming = Renaming.SERVICE to service.sidHex }
                IconWords(Icons.Filled.Description, stringResource(R.string.mux_programme_type), free) { typing = service.sidHex }
            }
            if (renaming == Renaming.SERVICE to service.sidHex) {
                LabelFields(free) { label, short -> ask("$questionRename $label", muxLabelBody(channel, service.sidHex, label, short)) }
            }
            Box {
                DropdownMenu(expanded = typing == service.sidHex, onDismissRequest = { typing = null }) {
                    DropdownMenuItem(text = { Text(off) }, onClick = {
                        typing = null
                        ask("$questionType ${service.label}: $off", muxProgrammeTypeBody(channel, service.sidHex, null))
                    })
                    (0..31).forEach { code ->
                        DropdownMenuItem(text = { Text("PTy $code") }, onClick = {
                            typing = null
                            ask("$questionType ${service.label}: $code", muxProgrammeTypeBody(channel, service.sidHex, code))
                        })
                    }
                }
            }
        }
    }

    control.subchannels.forEach { sub ->
        val name = stringResource(R.string.mux_subchannel, sub.id.toString())
        Panel(name + (sub.bitrateKbps?.let { " · ${it.toInt()} kbit/s" } ?: ""), Icons.Filled.Input) {
            sub.bitrateKbps?.let { FillBar((it / 384.0).coerceIn(0.0, 1.0).toFloat()) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconWords(Icons.Filled.PlayArrow, on, free) { ask("$questionInput $name: $on", muxInputBody(channel, sub.id, true)) }
                IconWords(Icons.Filled.Stop, off, free) { ask("$questionInput $name: $off", muxInputBody(channel, sub.id, false)) }
            }
        }
    }

    Panel(stringResource(R.string.mux_destination), Icons.Filled.Lan) {
        var number by rememberSaveable { mutableStateOf("1") }
        PlainField(number, { number = it.filter(Char::isDigit).take(2) }, stringResource(R.string.mux_destination_number))
        val chosen = number.toIntOrNull()?.takeIf { it in 1..16 }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconWords(Icons.Filled.PlayArrow, on, free && chosen != null) { chosen?.let { ask("$questionDestination $it: $on", muxDestinationBody(channel, it, true)) } }
            IconWords(Icons.Filled.Stop, off, free && chosen != null) { chosen?.let { ask("$questionDestination $it: $off", muxDestinationBody(channel, it, false)) } }
        }
    }

    Panel(stringResource(R.string.mux_announcement), Icons.Filled.Campaign) {
        var cluster by rememberSaveable { mutableStateOf("1") }
        var subchannel by rememberSaveable { mutableStateOf("") }
        var types by rememberSaveable { mutableStateOf("alarm") }
        val picked = types.split(",").filter { it.isNotEmpty() }
        PlainField(cluster, { cluster = it.filter(Char::isDigit).take(3) }, stringResource(R.string.mux_cluster))
        PlainField(subchannel, { subchannel = it.filter(Char::isDigit).take(2) }, stringResource(R.string.mux_announcement_subchannel))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MUX_ANNOUNCEMENTS.forEach { kind ->
                FilterChip(kind in picked, { types = (if (kind in picked) picked - kind else picked + kind).joinToString(",") }, { Text(announcementWords(kind)) })
            }
        }
        val start = cluster.toIntOrNull()?.let { muxAnnouncementBody(channel, it, picked, subchannel.toIntOrNull(), true) }
        val stop = cluster.toIntOrNull()?.let { muxAnnouncementBody(channel, it, emptyList(), null, false) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconWords(Icons.Filled.PlayArrow, stringResource(R.string.mux_start), free && start != null) { ask("$questionAnnounce $cluster: $on", start) }
            IconWords(Icons.Filled.Stop, stringResource(R.string.mux_stop), free && stop != null) { ask("$questionAnnounce $cluster: $off", stop) }
        }
    }

    asking?.let { order ->
        Confirm(order.question, {
            asking = null
            renaming = null
            mux.send(order.body)
        }, { asking = null })
    }
}

/** The multiplex as it runs and, for who may, the remote control of the multiplexer. */
@Composable
internal fun MuxPage(mux: MuxController) {
    LaunchedEffect(mux) {
        while (true) {
            mux.refreshSupervision()
            delay(SUPERVISION_MS)
        }
    }
    RemoteNotice(mux)
    Supervision(mux)
    Control(mux)
}
