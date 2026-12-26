// =============================================================================
// SYNWAVE - StationScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Status, programme, alarms, settings and system. Every state is told in words.
package es.electrohobby3d.synwave

import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.MonitorHeart
import es.electrohobby3d.synwave.model.Tone
import es.electrohobby3d.synwave.model.healthTone
import es.electrohobby3d.synwave.model.rfTone
import es.electrohobby3d.synwave.model.severityTone
import es.electrohobby3d.synwave.model.transmitterTone
import es.electrohobby3d.synwave.model.fractionOf
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val PAGE_PERIOD_MS = 3_000L
/** The level meters of the stations are read more often. */
private const val STATIONS_PERIOD_MS = 1_000L

private val CODES = mapOf(
    "health" to mapOf(
        "UNKNOWN" to R.string.state_unknown, "STARTING" to R.string.health_starting, "ONLINE" to R.string.health_online,
        "DEGRADED" to R.string.health_degraded, "WARNING" to R.string.sev_warning, "ERROR" to R.string.sev_error,
        "CRITICAL" to R.string.sev_critical, "MAINTENANCE" to R.string.health_maintenance, "OFFLINE" to R.string.health_offline,
    ),
    "ps_mode" to mapOf(
        "static" to R.string.ps_static, "frames" to R.string.ps_frames, "scroll" to R.string.ps_scroll, "words" to R.string.ps_words,
        "blocks" to R.string.ps_blocks,
    ),
    "rds_switch" to mapOf(
        "af" to R.string.rds_af, "other_stations" to R.string.sw_other, "ps_modes" to R.string.sw_ps_modes, "rt_messages" to R.string.sw_rt,
        "placeholders" to R.string.sw_placeholders, "sequence" to R.string.sw_sequence, "schedule" to R.string.sw_schedule,
        "timetable" to R.string.sw_timetable, "sources" to R.string.sw_sources,
    ),
    "power_reason" to mapOf(
        "off" to R.string.pr_off, "week" to R.string.pr_week, "date" to R.string.pr_date, "override" to R.string.pr_override,
        "default" to R.string.pr_default, "clock" to R.string.pr_clock,
    ),
    "rx_status" to mapOf("waiting" to R.string.rx_waiting, "receiving" to R.string.rx_receiving, "silent" to R.string.rx_silent),
    "tx" to mapOf(
        "STOPPED" to R.string.tx_stopped, "VALIDATING" to R.string.tx_validating, "PREPARING" to R.string.tx_preparing,
        "READY_MUTED" to R.string.tx_ready_muted, "TX_ACTIVE" to R.string.tx_active, "STOPPING" to R.string.tx_stopping,
        "FAULT_MUTED" to R.string.rf_fault_muted, "RECOVERY_REQUIRED" to R.string.tx_recovery,
    ),
    "cst" to mapOf(
        "BOOT_SAFE" to R.string.cst_boot_safe, "DISCOVERY" to R.string.cst_discovery, "SELF_TEST" to R.string.cst_self_test,
        "DISARMED_READY" to R.string.cst_disarmed_ready, "CONFIG_STAGING" to R.string.cst_config_staging, "CONFIG_VALIDATING" to R.string.cst_config_validating,
        "CONFIG_PREPARING" to R.string.cst_config_preparing, "CONFIG_COMMITTING" to R.string.cst_config_committing, "ARM_PENDING" to R.string.cst_arm_pending,
        "ARMED_MUTED" to R.string.cst_armed_muted, "TX_ACTIVE" to R.string.cst_tx_active, "FAULT_LATCHED" to R.string.cst_fault_latched,
        "RECOVERY_CHECK" to R.string.cst_recovery_check,
    ),
    "rf" to mapOf(
        "MUTED" to R.string.rf_muted, "ACTIVE" to R.string.rf_active, "FAULT-MUTED" to R.string.rf_fault_muted, "UNKNOWN" to R.string.state_unknown,
    ),
    "sev" to mapOf("INFO" to R.string.sev_info, "WARNING" to R.string.sev_warning, "ERROR" to R.string.sev_error, "CRITICAL" to R.string.sev_critical),
    "quality" to mapOf(
        "VALID" to R.string.q_valid, "STALE" to R.string.q_stale, "INVALID" to R.string.q_invalid, "UNAVAILABLE" to R.string.q_unavailable,
        "SENSOR_FAULT" to R.string.q_sensor_fault, "OUT_OF_RANGE" to R.string.q_out_of_range, "SATURATED" to R.string.q_saturated,
    ),
    "lock" to mapOf("OFF" to R.string.lock_off, "SET" to R.string.lock_set, "UNREADABLE" to R.string.lock_unreadable),
    "cfg" to mapOf(
        "CREATED" to R.string.cfg_created, "STAGED" to R.string.cfg_staged, "VALIDATED" to R.string.cfg_validated,
        "PREPARED" to R.string.cfg_prepared, "COMMITTED" to R.string.cfg_committed, "COMPLETE" to R.string.cfg_complete,
        "REJECTED" to R.string.cfg_rejected, "ABORTED" to R.string.cfg_aborted, "EXPIRED" to R.string.cfg_expired,
        "ROLLBACK_REQUIRED" to R.string.cfg_rollback,
    ),
    "step" to mapOf(
        "stage" to R.string.step_stage, "validate" to R.string.step_validate, "prepare" to R.string.step_prepare,
        "commit" to R.string.step_commit, "abort" to R.string.step_abort,
    ),
    "field" to mapOf(
        "service_label" to R.string.field_service_label, "short_label" to R.string.field_short_label, "radiotext" to R.string.field_radiotext,
        "dls" to R.string.field_dls, "audio_source" to R.string.field_audio_source, "announcements" to R.string.field_announcements,
    ),
    "an" to mapOf(
        "road_traffic" to R.string.an_road_traffic, "transport" to R.string.an_transport, "warning" to R.string.sev_warning,
        "news" to R.string.an_news, "weather" to R.string.an_weather, "event" to R.string.an_event, "special_event" to R.string.an_special_event,
        "programme_information" to R.string.an_programme_information, "sport" to R.string.an_sport, "financial" to R.string.an_financial,
    ),
    "cond" to mapOf(
        "TX_REQUEST" to R.string.cond_tx_request, "SYSTEM_READY" to R.string.cond_system_ready, "CONFIG_VALID" to R.string.cond_config_valid,
        "SIGNAL_READY" to R.string.cond_signal_ready, "FPGA_READY" to R.string.cond_fpga_ready, "DAC_READY" to R.string.cond_dac_ready,
        "CLOCKS_VALID" to R.string.cond_clocks_valid, "REFERENCE_OK" to R.string.cond_reference_ok, "PA_READY" to R.string.cond_pa_ready,
        "COOLING_OK" to R.string.cond_cooling_ok, "RF_PATH_VALID" to R.string.cond_rf_path_valid, "WATCHDOG_OK" to R.string.cond_watchdog_ok,
        "INTERLOCK_OK" to R.string.cond_interlock_ok, "NO_LATCHED_FAULT" to R.string.cond_no_latched_fault,
    ),
    "type" to mapOf("NUMBER" to R.string.type_number, "TEXT" to R.string.type_text, "BOOLEAN" to R.string.type_boolean),
)

/** A code of the server in words; one this version does not know is shown as it is. */
@Composable
internal fun said(group: String, code: String): String = CODES[group]?.get(code)?.let { stringResource(it) } ?: code

/** A name and what it says: side by side while it is short, one under the other when it is long. */
@Composable
internal fun Line(label: Int, value: String) {
    Line(stringResource(label), value)
}

@Composable
internal fun Line(name: String, value: String) {
    val whole = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }.padding(vertical = 2.dp)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    if (value.length <= SHORT_VALUE) {
        Row(whole, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(name, color = muted, modifier = Modifier.weight(1f))
            Text(value, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
    } else {
        Column(whole) {
            Text(name, color = muted)
            Text(value, fontWeight = FontWeight.SemiBold)
        }
    }
}

private const val SHORT_VALUE = 22

/** The icon of a section, by its title; a title with none of its own takes a plain mark. */
private fun headingIcon(label: Int): ImageVector = when (label) {
    R.string.section_audio -> Icons.Filled.MusicNote
    R.string.section_dab -> Icons.Filled.Radio
    R.string.section_rds -> Icons.Filled.Subtitles
    R.string.active_alarms -> Icons.Filled.NotificationsActive
    R.string.closed_alarms, R.string.recent_events -> Icons.Filled.History
    R.string.telemetry -> Icons.Filled.Speed
    R.string.next_change, R.string.preview_week, R.string.weekly_grid, R.string.one_off_events -> Icons.Filled.CalendarMonth
    R.string.current_settings, R.string.new_change, R.string.defaults -> Icons.Filled.Tune
    R.string.server_program, R.string.server_log -> Icons.Filled.Dns
    R.string.audit_log -> Icons.AutoMirrored.Filled.FactCheck
    R.string.stations_ensemble -> Icons.Filled.Hub
    R.string.air_destination, R.string.air_summary, R.string.override_title -> Icons.Filled.SettingsInputAntenna
    R.string.analyzer_fm_title, R.string.analyzer_markers, R.string.analyzer_signals, R.string.analyzer_tuning -> Icons.Filled.GraphicEq
    else -> Icons.AutoMirrored.Filled.Label
}

@Composable
internal fun Heading(label: Int) {
    HeadingRow(headingIcon(label), stringResource(label))
}

@Composable
internal fun Heading(label: String) {
    HeadingRow(Icons.AutoMirrored.Filled.Label, label)
}

@Composable
private fun HeadingRow(icon: ImageVector, label: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconBadge(icon, size = 32.dp)
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
}

@Composable
private fun Tick(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
        Text(label)
    }
}

/** Reads again while the page is on the screen. */
@Composable
fun StationPage(page: Page, station: StationController) {
    val what = when (page) {
        Page.BROADCAST -> Data.BROADCAST
        Page.PROGRAMME -> Data.PROGRAMME
        Page.ALARMS -> Data.ALARMS
        Page.SETTINGS -> Data.SETTINGS
        Page.SYSTEM -> Data.SYSTEM
        Page.STATIONS -> Data.STATIONS
        else -> Data.STATION
    }
    var now by remember { mutableStateOf(0) }
    LaunchedEffect(what) {
        while (true) {
            station.refresh(what)
            delay(if (what == Data.STATIONS) STATIONS_PERIOD_MS else PAGE_PERIOD_MS)
            // So that a reading that gets old is shown as old also when nothing arrives.
            now++
        }
    }
    if (station.signedOut) {
        Text(stringResource(R.string.notice_expired))
        return
    }
    station.notice?.let { Text(stringResource(noticeText(it), station.detail), color = MaterialTheme.colorScheme.error) }
    if (station.busy) Text(stringResource(R.string.working))
    val fresh = now >= 0 && station.fresh()
    // An auditor gets no status, so none is called old.
    if (!fresh && !station.auditOnly) Text(stringResource(R.string.data_old), color = MaterialTheme.colorScheme.error)
    when (what) {
        Data.STATION -> StatusBody(station, fresh)
        Data.BROADCAST -> BroadcastBody(station, fresh)
        Data.PROGRAMME -> ProgrammeBody(station, fresh)
        Data.ALARMS -> AlarmsBody(station, fresh)
        Data.SETTINGS -> SettingsBody(station, fresh)
        Data.SYSTEM -> SystemBody(station, fresh)
        Data.STATIONS -> StationsBody(station)
    }
}

@Composable
private fun StatusBody(station: StationController, fresh: Boolean) {
    val state = station.station ?: return
    var asking by remember { mutableStateOf(false) }
    var renewing by remember { mutableStateOf(false) }
    // The canonical state is the one to show; an older server only has the other.
    val words = if (state.canonical.isEmpty()) said("tx", state.state) else said("cst", state.canonical)
    val canonical = state.canonical.ifEmpty { state.state }
    val navigate = LocalNavigate.current
    val mute = if (fresh) state.mute else Mute.UNKNOWN
    Pairs(
        listOf(
            Tile(Icons.Filled.MonitorHeart, stringResource(R.string.health), said("health", if (fresh) state.health else "UNKNOWN"),
                if (fresh) healthTone(state.health) else Tone.IDLE, Page.SYSTEM),
            Tile(Icons.Filled.Bolt, stringResource(R.string.tx_state), if (fresh) words else "—",
                if (fresh) transmitterTone(canonical) else Tone.IDLE, Page.BROADCAST),
            Tile(Icons.Filled.SettingsInputAntenna, stringResource(R.string.rf_condition), said("rf", if (fresh) state.rfCondition else "UNKNOWN"),
                if (fresh) rfTone(state.rfCondition) else Tone.IDLE, Page.BROADCAST),
            Tile(Icons.AutoMirrored.Filled.VolumeOff, stringResource(R.string.mute_request_title), muteWords(mute), muteTone(mute), Page.BROADCAST),
        ),
    ) { tile, place -> StateTile(tile.icon, tile.label, tile.value, tile.tone, place) { navigate(tile.page) } }
    if (fresh) {
        state.reference?.let { Line(R.string.reference, it) }
        state.localOnly?.let { Line(R.string.local_only, said("lock", it)) }
        if (state.blockers.isNotEmpty()) {
            // The words are looked up first: joinToString does not take a composable.
            val words = state.blockers.map { said("cond", it) }
            Line(R.string.blockers, words.joinToString(", "))
        }
    }
    if (fresh && state.referenceLost && station.may(ARM)) {
        Button(onClick = { renewing = true }) { Text(stringResource(R.string.holdover_renew)) }
        if (renewing) {
            Confirm(stringResource(R.string.holdover_renew_confirm), {
                renewing = false
                station.renewHoldover()
            }, { renewing = false })
        }
    }
    if (station.may(INHIBIT)) Button(onClick = { asking = true }) { Text(stringResource(R.string.ask_mute)) }
    if (asking) {
        Confirm(stringResource(R.string.ask_mute_confirm), {
            asking = false
            station.requestMute()
        }, { asking = false }, sensitive = false)
    }
    if (featureOn(Feature.OUTPUTS)) AllOutputs(station, fresh)
    LiveReadings(station, fresh)
    Heading(R.string.active_alarms)
    val active = station.alarms.filter { it.active }
    if (active.isEmpty()) Text(stringResource(R.string.no_alarms))
    active.forEach { alarm ->
        val tone = severityTone(alarm.severity)
        Raised(Modifier.fillMaxWidth(), tint = toneColour(tone), onClick = { navigate(Page.ALARMS) }) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(toneIcon(tone), toneColour(tone))
                Text("${said("sev", alarm.severity)}: ${alarm.code}", modifier = Modifier.weight(1f))
            }
        }
    }
}

private class Tile(val icon: ImageVector, val label: String, val value: String, val tone: Tone, val page: Page)

private fun muteTone(mute: Mute): Tone = when (mute) {
    Mute.CONFIRMED -> Tone.GOOD
    Mute.REQUESTED, Mute.NO_REPORT, Mute.NO_TOKEN -> Tone.WARN
    Mute.UNCONFIRMED, Mute.REFUSED -> Tone.BAD
    Mute.UNKNOWN -> Tone.IDLE
}

@Composable
private fun muteWords(mute: Mute): String = stringResource(
    when (mute) {
        Mute.REQUESTED -> R.string.mute_requested
        Mute.CONFIRMED -> R.string.mute_confirmed
        Mute.UNCONFIRMED -> R.string.mute_unconfirmed
        Mute.NO_REPORT -> R.string.mute_no_report
        Mute.NO_TOKEN -> R.string.mute_no_token
        Mute.REFUSED -> R.string.mute_refused
        Mute.UNKNOWN -> R.string.mute_unknown
    },
)

@Composable
private fun FieldLines(fields: Fields, names: List<String>) {
    names.forEach { name ->
        val value = if (name == "announcements") {
            fields.announcements.map { said("an", it) }.joinToString(", ")
        } else {
            fields.texts[name].orEmpty()
        }
        Text(said("field", name) + ": " + value.ifEmpty { "—" }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun summary(fields: Fields): String {
    val texts = fields.texts.map { said("field", it.key) + ": " + it.value }
    val kinds = fields.announcements.map { said("an", it) }
    return (texts + kinds).joinToString(" · ").ifEmpty { "—" }
}

@Composable
private fun FieldEditor(fields: Fields, onChange: (Fields) -> Unit) {
    TEXT_LIMITS.forEach { (name, limit) ->
        PlainField(fields.texts[name].orEmpty(), { typed ->
            val value = typed.take(limit)
            onChange(fields.copy(texts = if (value.isEmpty()) fields.texts - name else fields.texts + (name to value)))
        }, said("field", name))
    }
    Text(stringResource(R.string.field_announcements), modifier = Modifier.fillMaxWidth())
    ANNOUNCEMENTS.forEach { kind ->
        Tick(said("an", kind), kind in fields.announcements) { on ->
            onChange(fields.copy(announcements = if (on) fields.announcements + kind else fields.announcements - kind))
        }
    }
}

@Composable
private fun ProgrammeBody(station: StationController, fresh: Boolean) {
    val programme = station.programme ?: return
    val free = fresh && !station.busy
    var override by remember { mutableStateOf<Fields?>(null) }
    var minutes by remember { mutableStateOf("") }
    // The entry being edited and the timetable it was read from.
    var editing by remember { mutableStateOf<Pair<Timetable, Entry>?>(null) }
    var removing by remember { mutableStateOf<Pair<Timetable, Entry>?>(null) }

    val edited = editing
    if (edited != null) {
        val (table, entry) = edited
        EntryEditor(entry, free, { editing = table to it }, {
            station.save(table, entry)
            editing = null
        }, { editing = null })
        return
    }

    Text(stringResource(R.string.programme_not_linked), modifier = Modifier.fillMaxWidth())
    Line(R.string.local_time, programme.localNow + " (" + programme.zone + ")")
    Heading(R.string.section_audio)
    FieldLines(programme.inForce, AUDIO_FIELDS)
    Heading(R.string.section_dab)
    FieldLines(programme.inForce, DAB_FIELDS)
    Heading(R.string.section_rds)
    FieldLines(programme.inForce, RDS_FIELDS)

    Heading(R.string.next_change)
    Text(programme.nextAt?.let { it + " — " + summary(programme.next) } ?: stringResource(R.string.nothing_scheduled), modifier = Modifier.fillMaxWidth())

    programme.override?.let { active ->
        Heading(R.string.override_title)
        Text(stringResource(R.string.override_active, active.actor, active.until ?: stringResource(R.string.until_released)))
        if (station.may(PROGRAMME)) OutlinedButton(enabled = free, onClick = station::release) { Text(stringResource(R.string.release)) }
    }
    if (station.may(PROGRAMME)) {
        val draft = override
        if (draft == null) {
            OutlinedButton(onClick = { override = Fields() }) { Text(stringResource(R.string.override_title)) }
        } else {
            Heading(R.string.override_title)
            FieldEditor(draft) { override = it }
            PlainField(minutes, { minutes = it.filter(Char::isDigit).take(5) }, stringResource(R.string.minutes))
            val wrong = minutes.isNotEmpty() && minutes.toInt() !in 1..10_080
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = free && !draft.isEmpty && !wrong, onClick = {
                    station.override(draft, minutes.toIntOrNull())
                    override = null
                }) { Text(stringResource(R.string.apply)) }
                TextButton(onClick = { override = null }) { Text(stringResource(R.string.cancel)) }
            }
        }
    }

    Heading(R.string.preview_week)
    if (station.preview.isEmpty()) Text(stringResource(R.string.nothing_scheduled))
    station.preview.take(40).forEach { Text(it.local + " — " + summary(it.fields), modifier = Modifier.fillMaxWidth()) }

    val table = station.timetable ?: return
    val mayEdit = station.may(CONFIGURE)
    if (mayEdit) OutlinedButton(onClick = { editing = table to table.defaults() }) { Text(stringResource(R.string.defaults)) }
    listOf(WEEKLY to R.string.weekly_grid, EVENTS to R.string.one_off_events).forEach { (kind, title) ->
        Heading(title)
        val entries = table.entries(kind)
        entries.forEach { entry ->
            val days = if (kind == WEEKLY) entry.days.map { dayName(it) }.joinToString(" ") + " " else ""
            Text(entry.name + " · " + days + entry.start + " – " + entry.end + " · " + summary(entry.fields), modifier = Modifier.fillMaxWidth())
            if (mayEdit) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { editing = table to entry }) { Text(stringResource(R.string.edit)) }
                    TextButton(enabled = free, onClick = { removing = table to entry }) { Text(stringResource(R.string.remove)) }
                }
            }
        }
        if (mayEdit && entries.size < ENTRIES_MAX) {
            TextButton(onClick = {
                editing = table to Entry(kind, kind.take(1) + "-" + newIdentifier().take(12), days = if (kind == WEEKLY) listOf(1, 2, 3, 4, 5) else emptyList())
            }) { Text(stringResource(R.string.add)) }
        }
    }
    removing?.let { (from, entry) ->
        Confirm(stringResource(R.string.remove_confirm, entry.name), {
            station.save(from, entry, remove = true)
            removing = null
        }, { removing = null })
    }
}

@Composable
private fun dayName(day: Int): String = stringResource(
    listOf(R.string.day_1, R.string.day_2, R.string.day_3, R.string.day_4, R.string.day_5, R.string.day_6, R.string.day_7)[(day - 1).coerceIn(0, 6)],
)

@Composable
private fun EntryEditor(entry: Entry, free: Boolean, onChange: (Entry) -> Unit, onSave: () -> Unit, onCancel: () -> Unit) {
    if (entry.kind == DEFAULTS) {
        Heading(R.string.defaults)
        PlainField(entry.zone, { onChange(entry.copy(zone = it.take(64))) }, stringResource(R.string.time_zone))
    } else {
        PlainField(entry.name, { onChange(entry.copy(name = it.take(64))) }, stringResource(R.string.entry_name))
        if (entry.kind == WEEKLY) {
            (1..7).forEach { day ->
                Tick(dayName(day), day in entry.days) { on -> onChange(entry.copy(days = if (on) entry.days + day else entry.days - day)) }
            }
        }
        val hint = if (entry.kind == WEEKLY) "HH:MM" else "YYYY-MM-DDTHH:MM"
        PlainField(entry.start, { onChange(entry.copy(start = it.take(16))) }, stringResource(R.string.start_time) + " (" + hint + ")")
        PlainField(entry.end, { onChange(entry.copy(end = it.take(16))) }, stringResource(R.string.end_time) + " (" + hint + ")")
    }
    FieldEditor(entry.fields) { onChange(entry.copy(fields = it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = free && isComplete(entry), onClick = onSave) { Text(stringResource(R.string.save)) }
        TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
    }
}

/** Turns the phone notices on or off; from Android 13 on the system is asked first. */
@Composable
private fun NoticeSwitch() {
    val context = LocalContext.current
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refused = !granted
        AlarmNoticeSetting.save(context, granted)
    }
    Tick(stringResource(R.string.notify_alarms), AlarmNoticeSetting.on) { on ->
        refused = false
        if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            AlarmNoticeSetting.save(context, on)
        }
    }
    Text(stringResource(if (refused) R.string.notify_refused else R.string.notify_hint), modifier = Modifier.fillMaxWidth())
}

@Composable
private fun EwsCard(station: StationController, ews: Ews, free: Boolean) {
    var ending by remember { mutableStateOf(false) }
    SettingsCard(stringResource(R.string.ews_title), pageIcon(Page.NOTICES)) {
        when {
            ews.active -> {
                Text(stringResource(R.string.ews_active, ews.until, ews.actor), color = MaterialTheme.colorScheme.error)
                Text(ews.text)
                if (!ews.rds) Text(stringResource(R.string.ews_no_rds), color = MaterialTheme.colorScheme.error)
                if (ews.broadcastFailed) Text(stringResource(R.string.ews_order_failed), color = MaterialTheme.colorScheme.error)
                if (station.may(PROGRAMME) && featureOn(Feature.EWS_END)) {
                    Button(enabled = free, onClick = { ending = true }) { Text(stringResource(R.string.ews_end)) }
                }
            }
            ews.enabled -> Text(stringResource(R.string.ews_idle))
            else -> Text(stringResource(R.string.ews_off))
        }
    }
    if (ending) {
        Confirm(stringResource(R.string.ews_end_confirm), {
            ending = false
            station.endEws()
        }, { ending = false })
    }
}

@Composable
private fun AlarmsBody(station: StationController, fresh: Boolean) {
    if (featureOn(Feature.EWS)) station.ews?.let { EwsCard(station, it, fresh && !station.busy) }
    var acknowledging by remember { mutableStateOf<Alarm?>(null) }
    var clearing by remember { mutableStateOf<Alarm?>(null) }
    val free = fresh && !station.busy
    NoticeSwitch()
    AlarmCounts(station.alarms.filter { it.active }.map { severityTone(it.severity) })
    listOf(true to R.string.active_alarms, false to R.string.closed_alarms).forEach { (active, title) ->
        Heading(title)
        val list = station.alarms.filter { it.active == active }
        if (list.isEmpty()) Text(stringResource(R.string.no_alarms))
        list.forEach { alarm ->
            val tone = if (alarm.active) severityTone(alarm.severity) else Tone.IDLE
            Raised(Modifier.fillMaxWidth(), tint = toneColour(tone).takeIf { alarm.active }) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconBadge(toneIcon(tone), toneColour(tone))
                    Text("${said("sev", alarm.severity)}: ${alarm.code}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                }
                Text(stringResource(R.string.since, alarm.startedAt))
                if (!alarm.active && alarm.updatedAt.isNotEmpty()) Text(stringResource(R.string.closed_at, alarm.updatedAt))
                if (alarm.latched) Text(stringResource(R.string.latched))
                alarm.acknowledgedBy?.let { Text(stringResource(R.string.acknowledged_by, it)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (alarm.acknowledgedBy == null && station.may(ACKNOWLEDGE)) {
                        OutlinedButton(enabled = free, onClick = { acknowledging = alarm }) { Text(stringResource(R.string.acknowledge)) }
                    }
                    if (alarm.active && alarm.latched && station.may(CLEAR_FAULT)) {
                        OutlinedButton(enabled = free, onClick = { clearing = alarm }) { Text(stringResource(R.string.clear_fault)) }
                    }
                }
            }
            }
        }
    }
    acknowledging?.let { alarm ->
        Confirm(stringResource(R.string.acknowledge_confirm, alarm.code), {
            station.acknowledge(alarm)
            acknowledging = null
        }, { acknowledging = null })
    }
    clearing?.let { alarm ->
        Confirm(stringResource(R.string.clear_fault_confirm, alarm.code), {
            station.clearFault(alarm)
            clearing = null
        }, { clearing = null })
    }
    Heading(R.string.recent_events)
    station.events.forEach { event ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val tone = severityTone(event.severity)
            Icon(toneIcon(tone), contentDescription = null, tint = toneColour(tone), modifier = Modifier.size(20.dp))
            Text("${event.time} ${said("sev", event.severity)} ${event.type}", modifier = Modifier.weight(1f))
        }
    }
}

/** How many alarms are active of each weight. */
@Composable
private fun AlarmCounts(tones: List<Tone>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Tone.BAD to (said("sev", "CRITICAL") + " · " + said("sev", "ERROR")),
            Tone.WARN to said("sev", "WARNING"),
            Tone.IDLE to said("sev", "INFO"),
        ).forEach { (tone, words) ->
            val count = tones.count { it == tone }
            StateTile(toneIcon(tone), words, count.toString(), if (count == 0) Tone.IDLE else tone, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SettingsBody(station: StationController, fresh: Boolean) {
    val settings = station.settings ?: return
    val free = fresh && !station.busy
    var rows by remember { mutableStateOf(listOf(SettingRow())) }
    var invalid by remember { mutableStateOf(false) }
    var committing by remember { mutableStateOf(false) }
    Line(R.string.generation, station.station?.generation?.toString() ?: "—")
    Heading(R.string.current_settings)
    if (settings.isEmpty()) Text(stringResource(R.string.no_settings))
    settings.forEach { (name, value) -> Text("$name: $value", modifier = Modifier.fillMaxWidth()) }
    if (!station.may(CONFIGURE)) {
        Text(stringResource(R.string.no_configure))
        return
    }
    Heading(R.string.new_change)
    Text(stringResource(R.string.change_note), modifier = Modifier.fillMaxWidth())
    val open = station.transaction
    if (open == null) {
        rows.forEachIndexed { index, row ->
            fun set(changed: SettingRow) {
                rows = rows.mapIndexed { at, old -> if (at == index) changed else old }
            }
            PlainField(row.name, { set(row.copy(name = it.take(64))) }, stringResource(R.string.setting_name))
            TextButton(onClick = { set(row.copy(type = SettingType.entries[(row.type.ordinal + 1) % SettingType.entries.size])) }) {
                Text(stringResource(R.string.setting_type) + ": " + said("type", row.type.name))
            }
            PlainField(row.value, { set(row.copy(value = it.take(256))) }, stringResource(R.string.setting_value))
            if (rows.size > 1) TextButton(onClick = { rows = rows.filterIndexed { at, _ -> at != index } }) { Text(stringResource(R.string.remove)) }
        }
        if (invalid) Text(stringResource(R.string.invalid_settings), color = MaterialTheme.colorScheme.error)
        if (rows.size < SETTINGS_MAX) TextButton(onClick = { rows = rows + SettingRow() }) { Text(stringResource(R.string.add)) }
        Button(enabled = free, onClick = { invalid = !station.create(rows) }) { Text(stringResource(R.string.create_change)) }
        return
    }
    Text("${open.id}: ${said("cfg", open.state)} (${open.baseGeneration} → ${open.targetGeneration})", modifier = Modifier.fillMaxWidth())
    open.report.forEach { (rule, result) -> Text("$rule: $result", modifier = Modifier.fillMaxWidth()) }
    stepsFor(open.state).forEach { step ->
        OutlinedButton(enabled = free, onClick = { if (step == "commit") committing = true else station.step(step) }) { Text(said("step", step)) }
    }
    if (stepsFor(open.state).isEmpty()) {
        OutlinedButton(onClick = {
            station.nextTransaction()
            rows = listOf(SettingRow())
        }) { Text(stringResource(R.string.new_change)) }
    }
    if (committing) {
        Confirm(stringResource(R.string.commit_confirm), {
            committing = false
            station.step("commit")
        }, { committing = false })
    }
}

@Composable
private fun SystemBody(station: StationController, fresh: Boolean) {
    var restarting by remember { mutableStateOf(false) }
    val state = station.station
    state?.let {
        StateTile(Icons.Filled.Favorite, stringResource(R.string.health), said("health", if (fresh) it.health else "UNKNOWN"),
            if (fresh) healthTone(it.health) else Tone.IDLE, Modifier.fillMaxWidth())
    }
    station.me?.let { StateTile(Icons.Filled.Person, it.actor, stringResource(roleText(it.role)), Tone.IDLE, Modifier.fillMaxWidth()) }
    val info = station.info
    if (station.administrator && info != null) {
        Heading(R.string.server_program)
        Text(stringResource(R.string.about_version, info.version))
        Line(R.string.platform, info.platform)
        StateTile(Icons.Filled.Timer, stringResource(R.string.uptime),
            "${info.uptimeSeconds / 86_400} d ${info.uptimeSeconds / 3600 % 24} h ${info.uptimeSeconds / 60 % 60} min", Tone.IDLE, Modifier.fillMaxWidth())
        fractionOf((info.totalMemory - info.freeMemory).toDouble(), info.totalMemory.toDouble())?.let { used ->
            val percent = (used * 100).toInt()
            RingGauge(used, "$percent %", stringResource(R.string.vis_memory_used), if (percent >= 90) Tone.WARN else Tone.IDLE, Modifier.fillMaxWidth())
        }
        Line(R.string.free_memory, "${info.freeMemory shr 20} / ${info.totalMemory shr 20} MiB")
        info.freeDisk?.let { StateTile(Icons.Filled.SdStorage, stringResource(R.string.free_disk), "${it shr 20} MiB", Tone.IDLE, Modifier.fillMaxWidth()) }
        info.mqttConnected?.let {
            StateTile(Icons.Filled.Cloud, stringResource(R.string.mqtt), stringResource(if (it) R.string.connected else R.string.not_connected),
                if (it) Tone.GOOD else Tone.BAD, Modifier.fillMaxWidth())
        }
        Line(R.string.active_alarms, "${info.activeAlarms} (${said("sev", "CRITICAL")}: ${info.criticalAlarms})")
        if (info.restartAvailable) {
            OutlinedButton(enabled = fresh && !station.busy, onClick = { restarting = true }) { Text(stringResource(R.string.restart_server)) }
        }
        if (restarting) {
            Confirm(stringResource(R.string.restart_confirm), {
                restarting = false
                station.restart()
            }, { restarting = false })
        }
        Heading(R.string.server_log)
        station.log.asReversed().forEach { Text(it, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall) }
    }
    if (station.may(AUDIT)) {
        Heading(R.string.audit_log)
        if (station.auditUnchecked) Text(stringResource(R.string.audit_no_check))
        station.auditCheck?.let { check ->
            if (check.intact) {
                Text(stringResource(R.string.audit_intact))
            } else {
                Text(stringResource(R.string.audit_broken, check.brokenAt?.let { (it + 1).toString() } ?: "—"), color = MaterialTheme.colorScheme.error)
            }
            Text(stringResource(R.string.audit_counts, check.entries, check.unsealed))
        }
        station.audit.asReversed().forEach { Text(it, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall) }
    }
}
