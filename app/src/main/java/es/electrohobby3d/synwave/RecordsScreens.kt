// =============================================================================
// SYNWAVE - RecordsScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// History and monthly report, checks before going on air and nodes. These pages only read; the mark in the corner says when data is simulated.
package es.electrohobby3d.synwave

import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import es.electrohobby3d.synwave.model.Tone
import es.electrohobby3d.synwave.model.fractionOf
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import java.util.Locale

private val PERIODS = listOf(1 to R.string.period_hour, 6 to R.string.period_6h, 24 to R.string.period_day, 168 to R.string.period_week)

private fun number(value: Double?): String = value?.let { String.format(Locale.getDefault(), "%.2f", it) } ?: "—"

@Composable
private fun Problem(records: RecordsController) {
    records.notice?.let { Text(stringResource(noticeText(it), records.detail), color = MaterialTheme.colorScheme.error) }
    if (records.busy) Text(stringResource(R.string.working))
}

/** The line of the mean with the band between the lowest and the highest of each span. */
@Composable
private fun Chart(series: HistorySeries) {
    val low = series.low ?: return
    val high = series.high ?: return
    val span = (high - low).takeIf { it > 0 } ?: 1.0
    val line = MaterialTheme.colorScheme.primary
    val band = line.copy(alpha = 0.25f)
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    Canvas(Modifier.fillMaxWidth().height(160.dp).clearAndSetSemantics { }) {
        val step = if (series.points.size > 1) size.width / (series.points.size - 1) else size.width
        fun y(value: Double) = (size.height * (1 - (value - low) / span)).toFloat()
        listOf(0f, size.height / 2, size.height).forEach { drawLine(grid, Offset(0f, it), Offset(size.width, it)) }
        val path = Path()
        var drawing = false
        series.points.forEachIndexed { index, point ->
            val x = index * step
            val value = point.value
            if (value == null) {
                drawing = false
            } else {
                if (point.min != null && point.max != null) drawLine(band, Offset(x, y(point.min)), Offset(x, y(point.max)), strokeWidth = maxOf(step, 2f))
                if (drawing) path.lineTo(x, y(value)) else path.moveTo(x, y(value))
                drawing = true
            }
        }
        drawPath(path, line, style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
fun HistoryPage(records: RecordsController, showReport: Boolean) {
    val language = stringResource(R.string.catalog_language)
    var chosen by rememberSaveable { mutableStateOf("") }
    var hours by rememberSaveable { mutableStateOf(24) }
    var open by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(records) {
        records.refreshChoices()
        records.refreshReport()
    }
    val context = LocalContext.current
    var saved by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val content = records.csv
        if (uri != null && content != null) {
            saved = runCatching { requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(content.toByteArray()) } }.isSuccess
            if (saved == true) records.csvSaved()
        }
    }
    Problem(records)
    val choices = records.readings
    val reading = choices.firstOrNull { "${it.metric}#${it.instance.orEmpty()}" == chosen } ?: choices.firstOrNull()
    fun label(item: Reading) = (records.catalog?.name(item.metric, language) ?: item.metric) + (item.instance?.let { " ($it)" } ?: "")
    if (reading == null) {
        Text(stringResource(R.string.not_available))
    } else {
        SettingsCard(stringResource(R.string.history_readings), pageIcon(Page.HISTORY)) {
            Box {
                OutlinedButton(onClick = { open = true }) { Text(label(reading)) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    choices.forEach { item ->
                        DropdownMenuItem(text = { Text(label(item)) }, onClick = {
                            open = false
                            chosen = "${item.metric}#${item.instance.orEmpty()}"
                        })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PERIODS.forEach { (value, text) -> FilterChip(selected = hours == value, onClick = { hours = value }, label = { Text(stringResource(text)) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !records.busy, onClick = { records.showHistory(reading.metric, reading.instance, hours) }) { Text(stringResource(R.string.history_show)) }
                OutlinedButton(enabled = !records.busy, onClick = {
                    saved = null
                    records.exportHistory(reading.metric, reading.instance, hours)
                }) { Text(stringResource(R.string.history_export)) }
            }
            if (records.csv != null) Button(onClick = { save.launch("$SYSTEM_PREFIX-history.csv") }) { Text(stringResource(R.string.save)) }
            saved?.let { Text(stringResource(if (it) R.string.history_saved else R.string.backup_not_saved)) }
            records.series?.let { series ->
                if (series.low == null) {
                    Text(stringResource(R.string.history_none))
                } else {
                    Chart(series)
                    Text(stringResource(R.string.history_range, number(series.low), number(series.high), series.unit))
                    Text(series.points.first().time + " – " + series.points.last().time, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    val report = records.report
    if (showReport && report != null) {
        SettingsCard(stringResource(R.string.report_title, report.month), pageIcon(Page.HISTORY)) {
            if (!report.complete) Text(stringResource(R.string.report_incomplete), style = MaterialTheme.typography.bodySmall)
            fractionOf(report.onAirHours, report.recordedHours)?.let { part ->
                RingGauge(part, "${(part * 100).toInt()} %", stringResource(R.string.vis_on_air_share), Tone.IDLE, Modifier.fillMaxWidth())
            }
            Text(stringResource(R.string.report_recorded, number(report.recordedHours)))
            Text(stringResource(R.string.report_on_air, number(report.onAirHours)))
            Text(stringResource(R.string.report_interruptions, report.interruptions?.toString() ?: "—"))
            Text(stringResource(R.string.report_alarms, report.alarms, report.unacknowledged))
        }
    }
}

/** The checks of the server; the conditions of the transmitter are named as on the status page. */
@Composable
private fun checkName(id: String): String = when (id) {
    "TELEMETRY_FRESH" -> stringResource(R.string.check_telemetry_fresh)
    "NO_CRITICAL_ALARM" -> stringResource(R.string.check_no_critical)
    "NO_OTHER_ALARM" -> stringResource(R.string.check_no_other)
    "STATE_SAVED" -> stringResource(R.string.check_state_saved)
    "REFERENCE_PRESENT" -> stringResource(R.string.check_reference)
    "LOCAL_LOCK_OPEN" -> stringResource(R.string.check_local_lock)
    "EMERGENCY_FILES" -> stringResource(R.string.check_emergency)
    "SCHEDULED_BACKUP" -> stringResource(R.string.check_backup)
    else -> said("cond", id)
}

@Composable
private fun resultWords(result: CheckResult): String = stringResource(
    when (result) {
        CheckResult.PASS -> R.string.result_pass
        CheckResult.WARNING -> R.string.sev_warning
        CheckResult.BLOCK -> R.string.result_block
        CheckResult.NOT_EVALUATED -> R.string.result_not_evaluated
        CheckResult.NOT_APPLICABLE -> R.string.result_not_applicable
        CheckResult.UNKNOWN -> R.string.state_unknown
    },
)

@Composable
fun ChecksPage(records: RecordsController) {
    LaunchedEffect(records) { records.refreshPreflight() }
    Problem(records)
    OutlinedButton(enabled = !records.busy, onClick = { records.refreshPreflight() }) { Text(stringResource(R.string.refresh)) }
    val preflight = records.preflight ?: return
    val verdict = if (preflight.ready) Tone.GOOD else Tone.BAD
    Raised(Modifier.fillMaxWidth(), tint = toneColour(verdict)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(toneIcon(verdict), toneColour(verdict), 56.dp)
            Text(
                stringResource(if (preflight.ready) R.string.checks_ready else R.string.checks_not_ready),
                style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
            )
        }
    }
    listOf("transmitter" to R.string.checks_transmitter, "server" to R.string.checks_server).forEach { (group, title) ->
        SettingsCard(stringResource(title), pageIcon(Page.CHECKS)) {
            preflight.checks.filter { it.group == group }.forEach {
                val tone = when (it.result) {
                    CheckResult.PASS -> Tone.GOOD
                    CheckResult.WARNING -> Tone.WARN
                    CheckResult.BLOCK -> Tone.BAD
                    else -> Tone.IDLE
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(toneIcon(tone), contentDescription = null, tint = toneColour(tone), modifier = Modifier.size(20.dp))
                    Text(
                        checkName(it.id) + ": " + resultWords(it.result),
                        color = if (it.result == CheckResult.BLOCK) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun nodeStatus(status: String): String = when (status) {
    "discovered" -> stringResource(R.string.node_discovered)
    "online" -> stringResource(R.string.node_online)
    "silent" -> stringResource(R.string.node_silent)
    "fault" -> stringResource(R.string.node_fault)
    "replaced" -> stringResource(R.string.node_replaced)
    "conflict" -> stringResource(R.string.node_conflict)
    else -> status
}

@Composable
fun NodesPage(records: RecordsController) {
    LaunchedEffect(records) { records.refreshNodes() }
    Problem(records)
    OutlinedButton(enabled = !records.busy, onClick = { records.refreshNodes() }) { Text(stringResource(R.string.refresh)) }
    val found = records.nodes ?: return
    if (found.nodes.isEmpty()) Text(stringResource(R.string.nodes_none))
    if (found.nodes.isNotEmpty()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(Tone.GOOD, R.string.node_online, found.nodes.count { it.status == "online" }),
                Triple(Tone.WARN, R.string.node_discovered, found.nodes.count { it.status == "discovered" || it.status == "replaced" }),
                Triple(Tone.BAD, R.string.node_fault, found.nodes.count { it.status == "silent" || it.status == "fault" || it.status == "conflict" }),
            ).forEach { (tone, words, count) ->
                StateTile(toneIcon(tone), stringResource(words), count.toString(), if (count == 0) Tone.IDLE else tone, Modifier.weight(1f))
            }
        }
    }
    found.nodes.forEach { node ->
        SettingsCard(node.id, pageIcon(Page.NODES)) {
            val tone = when (node.status) {
                "online" -> Tone.GOOD
                "discovered", "replaced" -> Tone.WARN
                "silent", "fault", "conflict" -> Tone.BAD
                else -> Tone.IDLE
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(toneIcon(tone), contentDescription = null, tint = toneColour(tone), modifier = Modifier.size(20.dp))
                Text(node.kind + " · " + nodeStatus(node.status), modifier = Modifier.weight(1f))
            }
            node.firmware?.let { Text(stringResource(R.string.node_firmware, it)) }
            node.seenSecondsAgo?.let { Text(stringResource(R.string.node_seen, it)) }
        }
    }
}
