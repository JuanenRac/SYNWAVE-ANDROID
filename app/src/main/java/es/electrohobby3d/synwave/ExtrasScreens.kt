// =============================================================================
// SYNWAVE - ExtrasScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Traffic announcements, RDS data sources, the chain on air, the verdicts of the RF analyzer, the multiplex output with
// its saved multiplexes and the scheduled installation. Each one has its switch on the "this application" page.
package es.electrohobby3d.synwave

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.unit.dp
import es.electrohobby3d.synwave.model.*
import kotlinx.coroutines.delay
import java.util.Locale

private const val VERDICTS_MS = 10_000L

private fun figure(value: Double?, unit: String, decimals: Int = 1): String =
    value?.let { "%.${decimals}f %s".format(Locale.getDefault(), it, unit).trim() } ?: "-"

@Composable
private fun yesNo(value: Boolean?): String =
    value?.let { stringResource(if (it) R.string.answer_yes else R.string.answer_no) } ?: "-"

@Composable
internal fun TrafficCard(editors: EditorsController) {
    if (!featureOn(Feature.RDS_TRAFFIC)) return
    val traffic = editors.traffic ?: return
    var minutes by remember { mutableStateOf("5") }
    // The station asked about, as a pair so that the own one (no pi) can be told from none.
    var starting by remember { mutableStateOf<Pair<String?, String>?>(null) }
    val may = editors.may(PROGRAMME) && !editors.busy
    SettingsCard(stringResource(R.string.rds_traffic_title), pageIcon(Page.BROADCAST)) {
        if (traffic.carriers.isEmpty()) Text(stringResource(R.string.rds_traffic_no_tp), style = MaterialTheme.typography.bodySmall)
        traffic.running.forEach { one ->
            val name = traffic.carriers.firstOrNull { it.pi == one.station }?.name ?: one.station ?: stringResource(R.string.rds_traffic_own)
            Line(name, stringResource(R.string.rds_traffic_until, one.until, one.actor))
            OutlinedButton(enabled = may, onClick = { editors.stopTraffic(one.station) }) { Text(stringResource(R.string.rds_traffic_stop)) }
        }
        if (traffic.carriers.isEmpty()) return@SettingsCard
        PlainField(minutes, { minutes = it.filter(Char::isDigit).take(2) }, stringResource(R.string.rds_traffic_minutes))
        val length = minutes.toIntOrNull()?.takeIf { it in 1..TRAFFIC_MINUTES_MAX }
        traffic.carriers.filter { carrier -> traffic.running.none { it.station == carrier.pi } }.forEach { carrier ->
            val name = if (carrier.pi == null) stringResource(R.string.rds_traffic_own) else carrier.name
            Button(enabled = may && length != null, onClick = { starting = carrier.pi to name }) {
                Text(stringResource(R.string.rds_traffic_start, name))
            }
        }
    }
    val asked = starting ?: return
    val length = minutes.toIntOrNull() ?: return
    Confirm(stringResource(R.string.rds_traffic_confirm, asked.second, length), {
        starting = null
        editors.startTraffic(asked.first, length)
    }, { starting = null })
}

private fun sourceStatus(status: String): Int = when (status) {
    "fresh" -> R.string.rds_source_fresh
    "stale" -> R.string.rds_source_stale
    "waiting" -> R.string.rds_source_waiting
    else -> R.string.rds_source_off
}

@Composable
internal fun SourcesCard(editors: EditorsController) {
    if (!featureOn(Feature.RDS_SOURCES)) return
    val sources = editors.sources ?: return
    SettingsCard(stringResource(R.string.rds_sources_title), pageIcon(Page.RDS)) {
        Text(stringResource(R.string.rds_sources_note), style = MaterialTheme.typography.bodySmall)
        if (sources.sources.isEmpty()) Text(stringResource(R.string.rds_sources_none))
        sources.sources.forEach { source ->
            val status = stringResource(sourceStatus(source.status))
            val help = listOf(source.type.uppercase(Locale.ROOT), status, source.error, source.shown).filter { it.isNotEmpty() }.joinToString(" · ")
            SwitchRow(source.name, help, source.enabled, editors.may(CONFIGURE) && !editors.busy) { editors.switchSource(source.id, it) }
        }
    }
}

private fun chainLink(link: String): Int = when (link) {
    "ok" -> R.string.chain_link_ok
    "stale" -> R.string.chain_link_stale
    "unreadable" -> R.string.chain_link_unreadable
    else -> R.string.chain_link_off
}

@Composable
internal fun AirChainCard(chain: OnAirChain?, fresh: Boolean) {
    if (!featureOn(Feature.AIR_CHAIN)) return
    if (chain == null || !chain.enabled) return
    val tone = if (!fresh || chain.link == "off") Tone.IDLE else if (chain.link != "ok") Tone.WARN else Tone.GOOD
    Panel(stringResource(R.string.chain_title), pageIcon(Page.BROADCAST), tone) {
        Line(R.string.chain_link, stringResource(chainLink(chain.link)))
        if (chain.simulated) Text(stringResource(R.string.simulated_data), style = MaterialTheme.typography.bodySmall)
        if (chain.link == "ok") {
            Line(R.string.chain_peak, figure(chain.peakHz?.div(1000), "kHz") + " / " + figure(chain.limitHz?.div(1000), "kHz"))
            Line(R.string.chain_over, figure(chain.overLimitMs, "ms", 0))
            Line(R.string.chain_power, figure(chain.powerDbr, "dBr"))
            Line(R.string.chain_stereo, yesNo(chain.stereo))
            Line(R.string.chain_pilot, figure(chain.pilotHz?.div(1000), "kHz", 2))
            Line(R.string.chain_rds_level, figure(chain.rdsDeviationHz?.div(1000), "kHz", 2))
            Line(R.string.chain_rds_sync, yesNo(chain.rdsSynchronised))
            if (chain.ps.isNotEmpty()) Line("PS", chain.ps)
            if (chain.radiotext.isNotEmpty()) Line("RT", chain.radiotext)
        }
        chain.ewsActive?.let { Line(R.string.ews_title, yesNo(it)) }
        chain.packets?.let { Line(R.string.chain_packets, it.toString()) }
        chain.outputErrors?.let { Line(R.string.chain_errors, it.toString()) }
        chain.inputs.forEach { Line(it.name, it.health.ifEmpty { "-" }) }
    }
}

private fun checkName(id: String): Int? = when (id) {
    "dab_mask" -> R.string.check_dab_mask
    "fm_mask" -> R.string.check_fm_mask
    "mer" -> R.string.check_mer
    "echo" -> R.string.check_echo
    "deviation" -> R.string.check_deviation
    "pilot" -> R.string.check_pilot
    "frequency" -> R.string.check_frequency
    "tii" -> R.string.check_tii
    else -> null
}

private fun checkState(state: String): Int = when (state) {
    "ok" -> R.string.check_within
    "exceeded" -> R.string.check_exceeded
    "off" -> R.string.check_off
    else -> R.string.check_undecided
}

private fun checkTone(state: String): Tone = when (state) {
    "ok" -> Tone.GOOD
    "exceeded" -> Tone.BAD
    else -> Tone.IDLE
}

@Composable
private fun verdict(passed: Boolean?): String =
    stringResource(passed?.let { if (it) R.string.check_within else R.string.check_exceeded } ?: R.string.check_undecided)

@Composable
internal fun AnalyzerVerdicts(analyzer: AnalyzerController) {
    if (!featureOn(Feature.ANALYZER_CHECKS)) return
    LaunchedEffect(analyzer) {
        while (true) {
            analyzer.refreshVerdicts()
            delay(VERDICTS_MS)
        }
    }
    analyzer.mask?.let { mask ->
        val state = mask.exceeded?.let { if (it) "exceeded" else "ok" } ?: "unknown"
        Panel(stringResource(R.string.check_dab_mask), pageIcon(Page.SPECTRUM), checkTone(state)) {
            Line(R.string.checks_rf_state, stringResource(checkState(state)))
            val limits = if (mask.limits == "critical_area") R.string.checks_rf_critical else R.string.checks_rf_other
            Line(R.string.checks_rf_mask, stringResource(limits))
            Line(R.string.checks_rf_margin, figure(mask.marginDb, "dB") + (mask.offsetHz?.let { " @ " + figure(it / 1000, "kHz", 0) } ?: ""))
            if (mask.simulated) Text(stringResource(R.string.simulated_data), style = MaterialTheme.typography.bodySmall)
        }
    }
    if (analyzer.limits.isNotEmpty()) {
        Panel(stringResource(R.string.checks_rf_title), pageIcon(Page.CHECKS), worstOf(analyzer.limits.map { checkTone(it.state) })) {
            analyzer.limits.forEach { check ->
                val name = checkName(check.id)?.let { stringResource(it) } ?: check.id
                val value = if (check.value.isEmpty()) "" else " (${check.value} ${check.unit})"
                val simulated = if (check.simulated) " *" else ""
                Line(name, stringResource(checkState(check.state)) + value + simulated)
            }
            if (analyzer.limits.any { it.simulated }) Text("* " + stringResource(R.string.simulated_data), style = MaterialTheme.typography.bodySmall)
        }
    }
    analyzer.history?.let { history ->
        Panel(stringResource(R.string.checks_fm_history), pageIcon(Page.HISTORY)) {
            Line(R.string.checks_fm_covered, history.coveredS?.let { clockText(it) } ?: "-")
            Line(R.string.chain_peak, figure(history.peakHz?.div(1000), "kHz"))
            Line(R.string.checks_fm_over, figure(history.overFraction?.times(100), "%", 2))
            Line(R.string.checks_fm_power, figure(history.mpxMaxDbr, "dBr"))
            Line(R.string.check_deviation, verdict(history.deviationPassed))
            Line(R.string.checks_fm_mpx, verdict(history.mpxPassed))
        }
    }
    analyzer.campaigns?.let { campaigns ->
        Panel(stringResource(R.string.checks_campaigns), pageIcon(Page.HISTORY)) {
            if (campaigns.running.isNotEmpty()) Line(campaigns.running, "${campaigns.done} / ${campaigns.points}")
            if (campaigns.names.isEmpty() && campaigns.runs.isEmpty()) Text(stringResource(R.string.checks_campaigns_none))
            campaigns.runs.takeLast(10).reversed().forEach { run ->
                val simulated = if (run.simulated) " *" else ""
                Line("${run.campaign} · ${run.started}", "${run.status} · ${run.points}$simulated")
            }
            if (campaigns.runs.any { it.simulated }) Text("* " + stringResource(R.string.simulated_data), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun OutputCard(controller: StationController, view: StationsView, fresh: Boolean) {
    if (!featureOn(Feature.STATION_OUTPUT) || !controller.mayChangeStations()) return
    val multiplex = view.report?.multiplex ?: return
    if (multiplex.on == null && multiplex.saved.isEmpty()) return
    var switching by remember { mutableStateOf<Boolean?>(null) }
    var loading by remember { mutableStateOf<String?>(null) }
    val free = fresh && !controller.busy
    Panel(stringResource(R.string.output_title), pageIcon(Page.STATIONS), if (fresh && multiplex.on == true) Tone.GOOD else Tone.IDLE) {
        multiplex.on?.let { on ->
            Line(R.string.output_state, stringResource(if (on) R.string.output_on else R.string.output_off))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = free && !on && view.mayOutput, onClick = { switching = true }) { Text(stringResource(R.string.output_start)) }
                OutlinedButton(enabled = free && on, onClick = { switching = false }) { Text(stringResource(R.string.output_stop)) }
            }
        }
        if (multiplex.saved.isNotEmpty()) {
            Text(stringResource(R.string.output_saved), style = MaterialTheme.typography.titleSmall)
            if (multiplex.loaded.isNotEmpty()) {
                val changed = if (multiplex.modified) " " + stringResource(R.string.output_modified) else ""
                Line(R.string.output_loaded, multiplex.loaded + changed)
            }
            multiplex.saved.forEach { saved ->
                Line(saved.name, stringResource(R.string.output_saved_size, saved.stations, saved.usedCu))
                OutlinedButton(enabled = free && view.maySetups, onClick = { loading = saved.name }) {
                    Text(stringResource(R.string.output_load, saved.name))
                }
            }
        }
    }
    switching?.let { on ->
        Confirm(stringResource(if (on) R.string.output_start_confirm else R.string.output_stop_confirm), {
            switching = null
            controller.saveOutput(on)
        }, { switching = null })
    }
    loading?.let { name ->
        Confirm(stringResource(R.string.output_load_confirm, name), {
            loading = null
            controller.loadMultiplex(name)
        }, { loading = null })
    }
}

@Composable
internal fun ScheduledCard(account: AccountController, scheduled: Scheduled, free: Boolean) {
    var asking by remember { mutableStateOf(false) }
    Panel(stringResource(R.string.scheduled_title), pageIcon(Page.UPDATES), Tone.WARN) {
        Line(scheduled.component, scheduled.version)
        Line(R.string.scheduled_at, scheduled.at)
        Line(R.string.scheduled_by, scheduled.by)
        if (Right.INSTALL_UPDATES in account.rights) {
            OutlinedButton(enabled = free, onClick = { asking = true }) { Text(stringResource(R.string.scheduled_cancel)) }
        }
    }
    if (asking) {
        Confirm(stringResource(R.string.scheduled_cancel_confirm, scheduled.component, scheduled.version), {
            asking = false
            account.cancelScheduled()
        }, { asking = false })
    }
}
