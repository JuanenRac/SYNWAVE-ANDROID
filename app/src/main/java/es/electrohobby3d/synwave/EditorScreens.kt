// =============================================================================
// SYNWAVE - EditorScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The pages that change RDS, the output level by time of day and the EDI reception.
package es.electrohobby3d.synwave

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.electrohobby3d.synwave.model.*
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.Locale

private const val POLL_MS = 5_000L

@Composable
private fun NoticeLine(editors: EditorsController) {
    editors.notice?.let { Text(stringResource(noticeText(it), editors.detail)) }
    if (editors.busy) Text(stringResource(R.string.working))
}

@Composable
private fun Chips(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

private fun profileName(profile: RdsProfile): Int = when (profile) {
    RdsProfile.BASIC -> R.string.profile_basic
    RdsProfile.INTERMEDIATE -> R.string.profile_intermediate
    RdsProfile.ADVANCED -> R.string.profile_advanced
    RdsProfile.COMPLETE -> R.string.profile_complete
    RdsProfile.RDS2 -> R.string.profile_rds2
}

@Composable
internal fun RdsPage(editors: EditorsController) {
    LaunchedEffect(editors) { editors.refreshRds() }
    NoticeLine(editors)
    Text(stringResource(R.string.rds_profile))
    Chips {
        RdsProfile.entries.forEach {
            FilterChip(
                selected = editors.profile == it,
                onClick = { editors.choose(it) },
                label = { Text(stringResource(profileName(it))) },
                leadingIcon = if (editors.profile == it) ({ Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp)) }) else null,
            )
        }
    }
    if (editors.profile == RdsProfile.RDS2) Text(stringResource(R.string.profile_rds2_note), style = MaterialTheme.typography.bodySmall)
    val doc = editors.rds
    if (doc == null) {
        OutlinedButton(onClick = { editors.refreshRds() }) { Text(stringResource(R.string.refresh)) }
        return
    }
    SettingsCard(stringResource(R.string.rds_on_air), pageIcon(Page.BROADCAST)) {
        Text(doc.onPs.ifEmpty { "-" }, style = MaterialTheme.typography.headlineSmall)
        if (doc.onRt.isNotEmpty()) Text(doc.onRt)
        if (!doc.encoderConnected) Text(stringResource(R.string.rds_no_encoder), style = MaterialTheme.typography.bodySmall)
    }
    if (editors.profile == RdsProfile.RDS2) doc.rds2?.let { Rds2Card(it) } ?: Text(stringResource(R.string.not_available))
    TrafficCard(editors)
    SourcesCard(editors)
    // the draft starts again when the server has a newer revision
    var draft by remember(doc.revision) { mutableStateOf(doc.settings.toString()) }
    var frequencies by remember(doc.revision) { mutableStateOf(frequencyText(doc.settings)) }
    val now = remember(draft) { JSONObject(draft) }
    fun set(name: String, value: Any) {
        draft = JSONObject(draft).put(name, value).toString()
    }
    val may = editors.may(CONFIGURE)

    @Composable
    fun flag(name: String, label: Int) = SwitchRow(stringResource(label), "", now.optBoolean(name), may) { set(name, it) }

    @Composable
    fun words(name: String, label: Int, limit: Int) = PlainField(now.optString(name), { set(name, it.take(limit)) }, stringResource(label))

    @Composable
    fun whole(name: String, label: Int) =
        PlainField(now.optString(name), { typed -> typed.filter(Char::isDigit).take(3).toIntOrNull()?.let { set(name, it) } }, stringResource(label))

    SettingsCard(stringResource(R.string.rds_data), pageIcon(Page.RDS)) {
        flag("enabled", R.string.rds_enabled)
        words("pi", R.string.rds_pi, 4)
        words("ps", R.string.rds_ps, 8)
        words("radiotext", R.string.rds_rt, 64)
        whole("pty", R.string.rds_pty)
        flag("tp", R.string.rds_tp)
        flag("music", R.string.rds_music)
        flag("clock_time", R.string.rds_ct)
    }
    val profile = editors.profile
    if (profile.shows(RdsProfile.INTERMEDIATE) && now.has("ps_mode")) {
        SettingsCard(stringResource(R.string.rds_name), pageIcon(Page.RDS)) {
            Chips {
                listOf("static", "frames", "scroll", "words", "blocks").forEach {
                    FilterChip(selected = now.optString("ps_mode") == it, enabled = may, onClick = { set("ps_mode", it) }, label = { Text(said("ps_mode", it)) })
                }
            }
            words("ps_text", R.string.rds_long_name, 64)
            whole("ps_seconds", R.string.rds_seconds)
            flag("follow_programme", R.string.rds_follow)
        }
    }
    if (profile.shows(RdsProfile.ADVANCED)) {
        SettingsCard(stringResource(R.string.rds_advanced), pageIcon(Page.SERVER_CONFIG)) {
            PlainField(frequencies, { typed ->
                frequencies = typed
                frequenciesOf(typed)?.let { set("af", org.json.JSONArray(it)) }
            }, stringResource(R.string.rds_af))
            if (frequenciesOf(frequencies) == null) Text(stringResource(R.string.rds_bad_value, "AF"), color = MaterialTheme.colorScheme.error)
            if (now.has("station_name")) words("station_name", R.string.rds_station_name, 64)
            val switches = now.optJSONObject("switches")
            switches?.keys()?.asSequence()?.toList()?.forEach { key ->
                SwitchRow(said("rds_switch", key), "", switches.optBoolean(key), may) {
                    set("switches", JSONObject(switches.toString()).put(key, it))
                }
            }
        }
    }
    val problem = rdsProblem(now) ?: if (frequenciesOf(frequencies) == null) "AF" else null
    if (problem != null) Text(stringResource(R.string.rds_bad_value, problem.uppercase(Locale.ROOT)), color = MaterialTheme.colorScheme.error)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = may && !editors.busy && problem == null && draft != doc.settings.toString(), onClick = { editors.saveRds(doc.revision, JSONObject(draft)) }) {
            Text(stringResource(R.string.save))
        }
        OutlinedButton(onClick = {
            draft = doc.settings.toString()
            frequencies = frequencyText(doc.settings)
        }) { Text(stringResource(R.string.discard)) }
    }
}

private val DAYS = listOf(R.string.day_1, R.string.day_2, R.string.day_3, R.string.day_4, R.string.day_5, R.string.day_6, R.string.day_7)

private fun db(value: Double?) = value?.let { String.format(Locale.getDefault(), "%.1f dB", it) } ?: "-"

@Composable
private fun SlotEditor(slot: LevelSlot, dated: Boolean, limit: Double?, may: Boolean, change: (LevelSlot) -> Unit, remove: () -> Unit) {
    var level by remember { mutableStateOf(slot.levelDb.toString()) }
    SwitchRow(stringResource(R.string.power_slot), db(slot.levelDb), slot.enabled, may) { change(slot.copy(enabled = it)) }
    PlainField(level, { typed ->
        level = typed.take(6)
        typed.replace(',', '.').toDoubleOrNull()?.let { change(slot.copy(levelDb = it)) }
    }, stringResource(R.string.power_level))
    PlainField(slot.from, { change(slot.copy(from = it.take(5))) }, stringResource(R.string.power_from))
    PlainField(slot.to, { change(slot.copy(to = it.take(5))) }, stringResource(R.string.power_to))
    if (dated) {
        PlainField(slot.date, { change(slot.copy(date = it.take(10))) }, stringResource(R.string.power_date))
    } else {
        Chips {
            DAYS.forEachIndexed { index, name ->
                val day = index + 1
                FilterChip(selected = day in slot.days, enabled = may, onClick = {
                    change(slot.copy(days = if (day in slot.days) slot.days - day else slot.days + day))
                }, label = { Text(stringResource(name)) })
            }
        }
    }
    if (!slotFits(slot, dated, limit)) Text(stringResource(R.string.power_bad_slot), color = MaterialTheme.colorScheme.error)
    OutlinedButton(enabled = may, onClick = remove) { Text(stringResource(R.string.power_remove)) }
}

@Composable
internal fun PowerPage(editors: EditorsController) {
    LaunchedEffect(editors) { editors.refreshPower() }
    NoticeLine(editors)
    Text(stringResource(R.string.power_note), style = MaterialTheme.typography.bodySmall)
    val doc = editors.power
    if (doc == null) {
        OutlinedButton(onClick = { editors.refreshPower() }) { Text(stringResource(R.string.refresh)) }
        return
    }
    var plan by remember(doc.revision) { mutableStateOf(doc.plan) }
    var fallback by remember(doc.revision) { mutableStateOf(doc.plan.defaultDb?.toString().orEmpty()) }
    val may = editors.may(CONFIGURE)
    SettingsCard(stringResource(R.string.power_now), pageIcon(Page.POWER)) {
        Text(db(doc.inForceDb), style = MaterialTheme.typography.headlineSmall)
        Text(said("power_reason", doc.reason))
        doc.limitDb?.let { Text(stringResource(R.string.power_limit, db(it))) }
    }
    LimitCard(editors, doc)
    SettingsCard(stringResource(R.string.power_grid), pageIcon(Page.PROGRAMME)) {
        SwitchRow(stringResource(R.string.power_enabled), "", plan.enabled, may) { plan = plan.copy(enabled = it) }
        PlainField(fallback, { typed ->
            fallback = typed.take(6)
            plan = plan.copy(defaultDb = typed.replace(',', '.').toDoubleOrNull())
        }, stringResource(R.string.power_default))
        PlainField(plan.rampSeconds.toString(), { plan = plan.copy(rampSeconds = (it.filter(Char::isDigit).take(3).toIntOrNull() ?: 0).coerceAtMost(600)) },
            stringResource(R.string.power_ramp))
    }
    listOf(false, true).forEach { dated ->
        val slots = if (dated) plan.dates else plan.week
        fun keep(next: List<LevelSlot>) {
            plan = if (dated) plan.copy(dates = next) else plan.copy(week = next)
        }
        SettingsCard(stringResource(if (dated) R.string.power_dates else R.string.power_week), pageIcon(Page.PROGRAMME)) {
            slots.forEachIndexed { index, slot ->
                // the key keeps the typed text of one slot from showing in another once one is removed
                androidx.compose.runtime.key(dated, index, slots.size) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SlotEditor(slot, dated, doc.limitDb, may, { next -> keep(slots.mapIndexed { i, old -> if (i == index) next else old }) },
                            { keep(slots.filterIndexed { i, _ -> i != index }) })
                    }
                }
            }
            OutlinedButton(enabled = may && slots.size < SLOTS_MAX, onClick = {
                keep(slots + if (dated) LevelSlot(date = java.time.LocalDate.now().toString()) else LevelSlot(days = (1..7).toList()))
            }) { Text(stringResource(R.string.power_add)) }
        }
    }
    val good = plan.week.all { slotFits(it, false, doc.limitDb) } && plan.dates.all { slotFits(it, true, doc.limitDb) } &&
        (plan.defaultDb == null || levelFits(plan.defaultDb!!, doc.limitDb))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = may && !editors.busy && good && plan != doc.plan, onClick = { editors.savePower(doc, plan) }) { Text(stringResource(R.string.save)) }
        OutlinedButton(onClick = {
            plan = doc.plan
            fallback = doc.plan.defaultDb?.toString().orEmpty()
        }) { Text(stringResource(R.string.discard)) }
    }
}

@Composable
internal fun ReceptionPage(editors: EditorsController) {
    LaunchedEffect(editors) {
        while (true) {
            editors.refreshReception()
            delay(POLL_MS)
        }
    }
    NoticeLine(editors)
    val rx = editors.reception ?: return
    if (!rx.enabled) {
        Text(stringResource(R.string.reception_off))
        return
    }
    if (rx.link != "ok") {
        Text(stringResource(R.string.reception_no_link))
        return
    }
    val may = rx.control && !editors.busy && (editors.may(CONFIGURE) || editors.may(ADMINISTER)) && featureOn(Feature.RECEPTION_SWITCHES)
    SettingsCard(stringResource(R.string.page_reception), pageIcon(Page.RECEPTION)) {
        Text(said("rx_status", rx.status.ifEmpty { "waiting" }))
        if (rx.ensemble.isNotEmpty()) Text(rx.ensemble, style = MaterialTheme.typography.titleMedium)
        if (!featureOn(Feature.RECEPTION_SWITCHES)) Text(stringResource(R.string.changes_off), style = MaterialTheme.typography.bodySmall)
        SwitchRow(stringResource(R.string.rx_multicast), "", rx.multicast, may) { editors.switchReception(receptionSwitch("multicast", it)) }
        SwitchRow(stringResource(R.string.rx_announce), "", rx.announce, may) { editors.switchReception(receptionSwitch("announce", it)) }
        SwitchRow(stringResource(R.string.rx_labels), "", rx.readLabels, may) { editors.switchReception(receptionSwitch("read_labels", it)) }
        SwitchRow(stringResource(R.string.rx_pcm), "", rx.pcm, may) { editors.switchReception(receptionSwitch("format", if (it) "pcm" else "coded")) }
    }
    if (rx.services.isNotEmpty()) SettingsCard(stringResource(R.string.dab_services), pageIcon(Page.STATIONS)) {
        rx.services.forEach { service ->
            SwitchRow(service.label.ifEmpty { service.sid }, listOf(service.what, service.problem).filter { it.isNotEmpty() }.joinToString(" · "),
                service.selected, may) { editors.switchReception(receptionSwitch("send", it, service.sid)) }
        }
    }
}
