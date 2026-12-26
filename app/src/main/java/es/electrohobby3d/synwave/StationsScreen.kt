// =============================================================================
// SYNWAVE - StationsScreen.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The DAB+ streaming stations: state, source in use, texts, level meters, alarms and the multiplex, and hearing one of them.
// They are added in SYNWAVE-STUDIO; the network settings and external encoders are in NetworkScreens.kt.
package es.electrohobby3d.synwave

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Link
import es.electrohobby3d.synwave.model.Tone
import es.electrohobby3d.synwave.model.fractionOf
import es.electrohobby3d.synwave.model.severityTone
import es.electrohobby3d.synwave.model.sourceTone
import es.electrohobby3d.synwave.model.worstOf
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
private fun Plain(text: String) {
    Text(text, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun sourceWords(code: String): String = when (code) {
    "main" -> stringResource(R.string.st_main)
    "backup" -> stringResource(R.string.st_backup)
    "file" -> stringResource(R.string.st_file)
    "silence" -> stringResource(R.string.st_silence)
    "off" -> stringResource(R.string.st_off)
    "external" -> stringResource(R.string.st_external)
    else -> code
}

@Composable
internal fun alarmWords(code: String): String = when (code) {
    "SILENCE" -> stringResource(R.string.sta_silence)
    "BACKUP" -> stringResource(R.string.sta_backup)
    "FILE" -> stringResource(R.string.sta_file)
    "DEAD_AIR" -> stringResource(R.string.sta_dead_air)
    "ENCODER" -> stringResource(R.string.sta_encoder)
    "MUX_INPUT" -> stringResource(R.string.sta_mux_input)
    "CHAIN" -> stringResource(R.string.sta_chain)
    "ZMQ_OFF" -> stringResource(R.string.sta_zmq_off)
    "ENCODER_FALLBACK" -> stringResource(R.string.sta_encoder_fallback)
    "PORT_TAKEN" -> stringResource(R.string.sta_port_taken)
    "CERTIFICATE" -> stringResource(R.string.sta_certificate)
    "LEVELLER_FALLBACK" -> stringResource(R.string.sta_leveller)
    else -> code
}

/** A framed block of the page with its title in the accent of the theme. */
@Composable
internal fun Panel(title: String, icon: ImageVector = Icons.Filled.Radio, tone: Tone = Tone.IDLE, content: @Composable () -> Unit) {
    val colour = if (tone == Tone.IDLE) MaterialTheme.colorScheme.primary else toneColour(tone)
    Raised(Modifier.fillMaxWidth(), tint = colour.takeIf { tone == Tone.WARN || tone == Tone.BAD }) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(icon, colour, 40.dp)
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (tone != Tone.IDLE) Icon(toneIcon(tone), contentDescription = null, tint = colour, modifier = Modifier.size(22.dp))
            }
            content()
        }
    }
}

@Composable
internal fun StationsBody(controller: StationController) {
    // Leaving the page ends the sound.
    DisposableEffect(Unit) { onDispose { controller.stopListening() } }
    // What is being written is dropped with another server or account.
    val drafts = remember(controller.server) { Drafts() }
    CompositionLocalProvider(LocalDrafts provides drafts) {
        // An open editor takes the whole page.
        if (!NetworkEditors(controller)) {
            StationsContent(controller)
            ChainCard(controller)
        }
    }
}

@Composable
private fun StationsContent(controller: StationController) {
    Plain(stringResource(R.string.stations_intro))
    if (controller.stationsMissing) {
        Plain(stringResource(R.string.stations_not_offered))
        return
    }
    if (controller.stationsSilent) Text(stringResource(R.string.stations_no_answer), color = MaterialTheme.colorScheme.error)
    val view = controller.stations ?: return
    val report = view.report
    if (!view.enabled || report == null) {
        Plain(stringResource(R.string.stations_off))
        return
    }
    val fresh = controller.stationsFresh()
    if (!fresh && !controller.stationsSilent) Text(stringResource(R.string.data_old), color = MaterialTheme.colorScheme.error)
    if (controller.listenFailed) Text(stringResource(R.string.stations_listen_failed), color = MaterialTheme.colorScheme.error)

    // The station being heard has its meters at the top, with the levels the server reports.
    report.stations.firstOrNull { it.id == controller.listening }?.let { one ->
        Panel(stringResource(R.string.stations_playing, one.name)) {
            key(one.id) { Meters(shownLevels(one, fresh), "station:${one.id}") }
            OutlinedButton(onClick = { controller.listen(one.id) }) { Text(stringResource(R.string.stations_stop_listen)) }
        }
    }

    Heading(R.string.stations_ensemble)
    Plain("${report.ensembleLabel} (${report.ensembleId})")
    Line(R.string.stations_channel, report.channel + " — " + stringResource(R.string.stations_not_air))
    Line(R.string.stations_encoder, report.encoder)
    Line(R.string.stations_capacity, "${report.capacityUsed ?: "—"} / ${report.capacityTotal ?: "—"}")
    val used = fractionOf(report.capacityUsed?.toDoubleOrNull(), report.capacityTotal?.toDoubleOrNull())
    if (used != null) RingGauge(used, "${(used * 100).toInt()} %", stringResource(R.string.stations_capacity), if (used > 0.95f) Tone.WARN else Tone.IDLE, Modifier.fillMaxWidth())
    val sources = if (fresh) worstOf(report.stations.map { sourceTone(it.source) }) else Tone.IDLE
    val running = if (fresh) worstOf(report.alarms.map { severityTone(it.severity) } + Tone.GOOD) else Tone.IDLE
    val chain = report.stations.map { it.name + ": " + sourceWords(it.source) }
    SignalPath(
        listOf(
            PathBlock(Icons.Filled.Radio, stringResource(R.string.stations_source), report.stations.size.toString(), sources, chain, fresh && report.stations.isNotEmpty()),
            PathBlock(Icons.Filled.Memory, stringResource(R.string.stations_encoder), report.encoder, if (fresh) Tone.GOOD else Tone.IDLE, emptyList(), fresh),
            PathBlock(
                Icons.Filled.Hub, stringResource(R.string.stations_ensemble), report.ensembleLabel, if (fresh) Tone.GOOD else Tone.IDLE,
                listOf(report.ensembleId, stringResource(R.string.stations_capacity) + ": ${report.capacityUsed ?: "—"} / ${report.capacityTotal ?: "—"}"), fresh,
            ),
            PathBlock(
                Icons.Filled.Link, stringResource(R.string.stations_chain), report.chainState ?: "—", running,
                listOf(stringResource(R.string.frames) + ": " + (report.chainFrames ?: "—"), stringResource(R.string.stations_not_air)),
            ),
        ),
    )
    LevellerLines(controller, view, null)
    Line(R.string.stations_chain, report.chainState ?: "—")
    Line(R.string.frames, report.chainFrames ?: "—")

    Heading(R.string.active_alarms)
    if (report.alarms.isEmpty()) Plain(stringResource(R.string.no_alarms))
    report.alarms.forEach { alarm ->
        val name = report.stations.firstOrNull { it.id == alarm.station }?.name
        val words = alarmWords(alarm.code)
        val tone = severityTone(alarm.severity)
        Raised(Modifier.fillMaxWidth(), tint = toneColour(tone)) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(toneIcon(tone), toneColour(tone), 36.dp)
                Text(said("sev", alarm.severity.uppercase(Locale.ROOT)) + ": " + (name?.let { "$it: " } ?: "") + words, modifier = Modifier.weight(1f))
            }
        }
    }

    StationNetworkCard(controller, view)
    OutputCard(controller, view, fresh)

    if (report.stations.isEmpty()) Plain(stringResource(R.string.stations_none))
    report.stations.forEach { one ->
        key(one.id) {
            val tone = if (!fresh) Tone.IDLE else worstOf(one.alarms.map { severityTone(it.severity) } + sourceTone(one.source))
            Panel(one.name, tone = tone) {
                Line(R.string.stations_source, sourceWords(one.source))
                // An external encoder is neither heard nor metered here: where it is listened for, instead.
                val external = externalOf(one.externalEncoder)
                CodingLines(controller, view, one)
                LevellerLines(controller, view, one)
                if (external.off) {
                    Meters(shownLevels(one, fresh), "station:${one.id}")
                } else {
                    Line(R.string.ext_title, "${externalName(external.kind)}  ${external.address}:${external.port}")
                }
                Line(R.string.stations_stream_title, one.title.ifEmpty { "—" })
                Line(R.string.stations_dls, one.dls.ifEmpty { "—" })
                when (one.certificate) {
                    "off" -> Text(stringResource(R.string.sta_tls_off), color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth())
                    "address_only" -> Plain(stringResource(R.string.sta_tls_hls))
                }
                one.alarms.forEach { Text(alarmWords(it.code), color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth()) }
                Text(
                    "${one.label} · ${one.serviceId} · ${one.bitrateKbps ?: "—"} kbit/s",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth(),
                )
                val heard = controller.listening == one.id
                if (heard || external.off) {
                    OutlinedButton(enabled = heard || one.source != "off", onClick = { controller.listen(one.id) }) {
                        Text(stringResource(if (heard) R.string.stations_stop_listen else R.string.stations_listen))
                    }
                }
                ExternalButton(controller, view, one)
            }
        }
    }
}
