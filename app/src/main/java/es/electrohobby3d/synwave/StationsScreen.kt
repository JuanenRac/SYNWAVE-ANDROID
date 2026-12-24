// =============================================================================
// SYNWAVE - StationsScreen.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The DAB+ streaming stations: state, source in use, texts, level meters, alarms and the multiplex, and hearing one of them.
// They are added and changed in SYNWAVE-STUDIO.
package es.electrohobby3d.synwave

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
private fun Plain(text: String) {
    Text(text, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun sourceWords(code: String): String = when (code) {
    "main" -> stringResource(R.string.st_main)
    "backup" -> stringResource(R.string.st_backup)
    "file" -> stringResource(R.string.st_file)
    "silence" -> stringResource(R.string.st_silence)
    "off" -> stringResource(R.string.st_off)
    else -> code
}

@Composable
private fun alarmWords(code: String): String = when (code) {
    "SILENCE" -> stringResource(R.string.sta_silence)
    "BACKUP" -> stringResource(R.string.sta_backup)
    "FILE" -> stringResource(R.string.sta_file)
    "DEAD_AIR" -> stringResource(R.string.sta_dead_air)
    "ENCODER" -> stringResource(R.string.sta_encoder)
    "MUX_INPUT" -> stringResource(R.string.sta_mux_input)
    "CHAIN" -> stringResource(R.string.sta_chain)
    else -> code
}

/** One channel: a bar for the RMS level and the numbers beside it. */
@Composable
private fun Meter(name: String, peak: Double?, rms: Double?) {
    fun number(value: Double?) = value?.let { String.format(Locale.getDefault(), "%.0f", it) }
    val none = stringResource(R.string.stations_no_level)
    val words = if (peak == null && rms == null) none else stringResource(R.string.stations_level, number(peak) ?: "—", number(rms) ?: "—")
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(name)
        // The numbers beside it say the same, so the bar is not read out twice.
        LinearProgressIndicator(progress = { meterFill(rms) }, modifier = Modifier.weight(1f).clearAndSetSemantics { }, drawStopIndicator = {})
        Text(words, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun StationsBody(controller: StationController) {
    // Leaving the page ends the sound.
    DisposableEffect(Unit) { onDispose { controller.stopListening() } }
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

    Heading(R.string.stations_ensemble)
    Plain("${report.ensembleLabel} (${report.ensembleId})")
    Line(R.string.stations_channel, report.channel + " — " + stringResource(R.string.stations_not_air))
    Line(R.string.stations_encoder, report.encoder)
    Line(R.string.stations_capacity, "${report.capacityUsed ?: "—"} / ${report.capacityTotal ?: "—"}")
    Line(R.string.stations_chain, report.chainState ?: "—")
    Line(R.string.frames, report.chainFrames ?: "—")

    Heading(R.string.active_alarms)
    if (report.alarms.isEmpty()) Plain(stringResource(R.string.no_alarms))
    report.alarms.forEach { alarm ->
        val name = report.stations.firstOrNull { it.id == alarm.station }?.name
        val words = alarmWords(alarm.code)
        Text(
            said("sev", alarm.severity.uppercase(Locale.ROOT)) + ": " + (name?.let { "$it: " } ?: "") + words,
            color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth(),
        )
    }

    if (report.stations.isEmpty()) Plain(stringResource(R.string.stations_none))
    report.stations.forEach { one ->
        Heading(one.name)
        Line(R.string.stations_source, sourceWords(one.source))
        Meter(stringResource(R.string.stations_left), one.levels?.peakLeft, one.levels?.rmsLeft)
        Meter(stringResource(R.string.stations_right), one.levels?.peakRight, one.levels?.rmsRight)
        Line(R.string.stations_stream_title, one.title.ifEmpty { "—" })
        Line(R.string.stations_dls, one.dls.ifEmpty { "—" })
        one.alarms.forEach { Text(alarmWords(it.code), color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth()) }
        Text("${one.label} · ${one.serviceId} · ${one.bitrateKbps ?: "—"} kbit/s", style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth())
        val heard = controller.listening == one.id
        OutlinedButton(enabled = heard || one.source != "off", onClick = { controller.listen(one.id) }) {
            Text(stringResource(if (heard) R.string.stations_stop_listen else R.string.stations_listen))
        }
    }
}
