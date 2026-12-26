// =============================================================================
// SYNWAVE - EquipmentScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Continuity, the recorder with its black box, what each role may do and the plan of RDS2, drawn with tiles, buttons and
// gauges. An offer is taken on the air page, with its own confirmations; nothing here reaches the transmitter.
package es.electrohobby3d.synwave

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.electrohobby3d.synwave.model.*
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val CONTINUITY_MS = 3_000L
private const val RECORDER_MS = 5_000L
private const val SHOWN_FILES = 40
private val PERIODS = listOf(1 to R.string.rec_h1, 6 to R.string.rec_h6, 24 to R.string.rec_h24, 168 to R.string.rec_d7)
private val STREAM_NAMES = listOf("audio", "eti", "edi")

private fun moment(ms: Long): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.MEDIUM).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(ms))

private fun moment(iso: String): String = runCatching { moment(Instant.parse(iso).toEpochMilli()) }.getOrDefault(iso.ifEmpty { "-" })

internal fun sizeText(bytes: Long?): String {
    if (bytes == null) return "-"
    if (bytes < 1024) return "$bytes B"
    var size = bytes / 1024.0
    var unit = 0
    val units = listOf("KiB", "MiB", "GiB", "TiB")
    while (size >= 1024 && unit < units.lastIndex) {
        size /= 1024
        unit++
    }
    return "%.${if (size < 10) 1 else 0}f %s".format(Locale.getDefault(), size, units[unit])
}

@Composable
private fun Notices(equipment: EquipmentController) {
    equipment.notice?.let { Text(stringResource(noticeText(it), equipment.detail)) }
    if (equipment.busy) Text(stringResource(R.string.working))
}

@Composable
private fun Truth(value: Boolean?): String = value?.let { stringResource(if (it) R.string.answer_yes else R.string.answer_no) } ?: "-"

@Composable
private fun Wrong(text: Int) = Text(stringResource(text), color = MaterialTheme.colorScheme.error)

@Composable
private fun IconButtonWords(icon: ImageVector, words: String, enabled: Boolean = true, filled: Boolean = false, onClick: () -> Unit) {
    val body: @Composable () -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(" $words")
    }
    if (filled) Button(onClick, enabled = enabled) { body() } else OutlinedButton(onClick, enabled = enabled) { body() }
}

private fun offerName(state: String): Int = when (state) {
    "not_applicable" -> R.string.offer_not_applicable
    "refused" -> R.string.offer_refused
    "waiting" -> R.string.offer_waiting
    "offered" -> R.string.offer_offered
    "taken" -> R.string.offer_taken
    else -> R.string.offer_off
}

private fun offerTone(state: String): Tone = when (state) {
    "refused" -> Tone.BAD
    "waiting", "offered" -> Tone.WARN
    "taken" -> Tone.GOOD
    else -> Tone.IDLE
}

/** The three steps of an offer; the one it is at is lit. */
@Composable
private fun Steps(state: String, icon: ImageVector) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("waiting" to Icons.Filled.HourglassTop, "offered" to icon, "taken" to Icons.Filled.CheckCircle).forEachIndexed { index, (step, mark) ->
            val tone = if (step == state) offerTone(state) else Tone.IDLE
            StateTile(mark, "${index + 1}", stringResource(offerName(step)), tone, Modifier.weight(1f))
        }
    }
}

@Composable
private fun OfferPanel(title: Int, icon: ImageVector, offer: Offer?, continuity: Continuity, equipment: EquipmentController) {
    val navigate = LocalNavigate.current
    Panel(stringResource(title), icon, offer?.let { offerTone(it.state) } ?: Tone.IDLE) {
        if (offer == null) {
            Text(stringResource(R.string.cont_no_answer))
            return@Panel
        }
        Line(R.string.cont_state, stringResource(offerName(offer.state)))
        Steps(offer.state, icon)
        // The sentence of the supervisor, as it came.
        if (offer.reason.isNotEmpty()) Text(offer.reason, style = MaterialTheme.typography.bodySmall)
        if (offer.state == "offered") {
            when {
                !continuity.armEnabled -> Wrong(R.string.cont_arm_off)
                !equipment.may("arm") -> Wrong(R.string.cont_no_arm)
                else -> IconButtonWords(Icons.Filled.SettingsInputAntenna, stringResource(R.string.cont_take), filled = true) { navigate(Page.BROADCAST) }
            }
            Text(stringResource(R.string.cont_take_hint), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun ContinuityPage(equipment: EquipmentController) {
    LaunchedEffect(equipment) {
        while (true) {
            equipment.refreshContinuity()
            delay(CONTINUITY_MS)
        }
    }
    Notices(equipment)
    Text(stringResource(R.string.cont_intro), style = MaterialTheme.typography.bodySmall)
    val continuity = equipment.continuity ?: return
    if (!continuity.enabled) {
        Panel(stringResource(R.string.page_continuity), Icons.Filled.Restore) {
            Line(R.string.cont_state, stringResource(R.string.offer_off))
            Text(stringResource(R.string.cont_off_how), style = MaterialTheme.typography.bodySmall)
        }
        return
    }
    if (!continuity.available) Wrong(R.string.cont_no_supervisor) else if (continuity.link != "ok") Wrong(R.string.cont_no_answer)
    if (continuity.peerAlarm == "PEER_LOST") Wrong(R.string.cont_peer_lost)
    if (continuity.peerAlarm == "PEER_FAILED") Wrong(R.string.cont_peer_failed)
    OfferPanel(R.string.cont_resume, Icons.Filled.Restore, continuity.resume, continuity, equipment)
    OfferPanel(R.string.cont_standby, Icons.Filled.SwapHoriz, continuity.standby, continuity, equipment)
    if (continuity.wasOnAir == true) Text(stringResource(R.string.cont_was_on_air))
    val peerTone = when {
        continuity.link != "ok" -> Tone.IDLE
        continuity.peerAlarm.isNotEmpty() -> Tone.BAD
        continuity.lastReport.isEmpty() -> Tone.IDLE
        else -> Tone.GOOD
    }
    Pairs(listOf(false, true)) { other, place ->
        if (other) {
            val last = if (continuity.lastReport.isEmpty()) "-" else moment(continuity.lastReport)
            StateTile(Icons.Filled.Dns, stringResource(R.string.cont_other_unit), last, peerTone, place)
        } else {
            StateTile(Icons.Filled.Dns, stringResource(R.string.cont_this_unit), stringResource(R.string.cont_sent_ok) + ": " + Truth(continuity.sentOk),
                if (continuity.link == "ok") Tone.GOOD else Tone.IDLE, place)
        }
    }
    Line(R.string.cont_sends, Truth(continuity.sends))
    Line(R.string.cont_receives, Truth(continuity.receives))
}

private class Figure(val icon: ImageVector, val name: Int, val value: String, val tone: Tone = Tone.IDLE)

@Composable
private fun RecorderStatus(recorder: Recorder) {
    val tone = when {
        !recorder.enabled -> Tone.IDLE
        recorder.link != "ok" || recorder.noSpace == true -> Tone.BAD
        else -> Tone.GOOD
    }
    Panel(stringResource(R.string.rec_status), Icons.Filled.FiberManualRecord, tone) {
        if (!recorder.enabled) {
            Line(R.string.cont_state, stringResource(R.string.offer_off))
            Text(stringResource(R.string.rec_off_how), style = MaterialTheme.typography.bodySmall)
            return@Panel
        }
        if (recorder.link != "ok") Wrong(R.string.rec_unreachable)
        if (recorder.noSpace == true) Wrong(R.string.rec_no_space)
        val dropped = if ((recorder.droppedBytes ?: 0) > 0) Tone.WARN else Tone.IDLE
        val figures = listOf(
            Figure(Icons.Filled.Inventory2, R.string.rec_kept, sizeText(recorder.bytes)),
            Figure(Icons.Filled.Warning, R.string.rec_dropped, sizeText(recorder.droppedBytes), dropped),
            Figure(Icons.Filled.Error, R.string.rec_errors, recorder.errors?.toString() ?: "-", if ((recorder.errors ?: 0) > 0) Tone.WARN else Tone.IDLE),
            Figure(Icons.Filled.Flag, R.string.rec_marks, recorder.marks?.toString() ?: "-"),
            Figure(Icons.Filled.GraphicEq, R.string.rec_codec, recorder.codec.ifEmpty { "-" }),
            Figure(Icons.Filled.Flag, R.string.rec_marks_lost, recorder.marksLost.toString(), if (recorder.marksLost > 0) Tone.WARN else Tone.IDLE),
        )
        Pairs(figures) { figure, place -> StateTile(figure.icon, stringResource(figure.name), figure.value, figure.tone, place) }
        if (recorder.codecFallback == true) Wrong(R.string.rec_fallback)
        if (recorder.marksAlarms) Text(stringResource(R.string.rec_auto_marks), style = MaterialTheme.typography.bodySmall)
    }
}

/** A bar for each file and a line for each mark on one time axis; a file still open reaches the end. */
@Composable
private fun Timeline(items: List<Segment>, marks: List<RecorderMark>, from: Long, to: Long, chosen: String?) {
    val rows = STREAM_NAMES.filter { name -> items.any { it.stream == name } }
    val height = 22 * maxOf(1, rows.size)
    val bar = MaterialTheme.colorScheme.primary
    val picked = toneColour(Tone.WARN)
    val flag = MaterialTheme.colorScheme.error
    val words = stringResource(R.string.rec_timeline)
    Canvas(Modifier.fillMaxWidth().height(height.dp).semantics { contentDescription = words }) {
        val span = maxOf(1L, to - from).toFloat()
        fun x(time: Long) = ((time - from) / span).coerceIn(0f, 1f) * size.width
        val row = size.height / maxOf(1, rows.size)
        items.forEach { item ->
            val at = rows.indexOf(item.stream)
            if (at >= 0) {
                val left = x(item.startMs)
                val width = maxOf(2.dp.toPx(), x(item.endMs ?: to) - left)
                drawRect(if (item.file == chosen) picked else bar, Offset(left, at * row + row * 0.2f), Size(width, row * 0.6f))
            }
        }
        marks.forEach { drawLine(flag, Offset(x(it.timeMs), 0f), Offset(x(it.timeMs), size.height), 2.dp.toPx()) }
    }
    if (rows.isNotEmpty()) Text(rows.joinToString(" · "), style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun Files(equipment: EquipmentController) {
    var chosen by remember { mutableStateOf<String?>(null) }
    var shown by remember { mutableStateOf(SHOWN_FILES) }
    val segments = equipment.segments
    Panel(stringResource(R.string.rec_files), Icons.Filled.Inventory2) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PERIODS.forEach { (hours, name) ->
                FilterChip(equipment.hours == hours, { equipment.refreshFiles(hours = hours) }, { Text(stringResource(name)) })
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf("") + STREAM_NAMES).forEach { name ->
                FilterChip(equipment.stream == name, { equipment.refreshFiles(stream = name) },
                    { Text(if (name.isEmpty()) stringResource(R.string.rec_all) else name) })
            }
        }
        OutlinedButton(onClick = { equipment.refreshFiles() }) { Text(stringResource(R.string.refresh)) }
        if (segments == null) return@Panel
        if (segments.items.isEmpty()) Text(stringResource(R.string.rec_no_files))
        if (segments.items.isNotEmpty() || equipment.marks.isNotEmpty()) {
            Timeline(segments.items, equipment.marks, equipment.spanFrom, equipment.spanTo, chosen)
        }
        segments.items.take(shown).forEach { item ->
            val icon = if (item.stream == "audio") Icons.Filled.GraphicEq else Icons.Filled.SettingsInputAntenna
            FilterChip(chosen == item.file, { chosen = if (chosen == item.file) null else item.file },
                { Text(moment(item.startMs) + " · " + item.stream + " · " + sizeText(item.bytes)) },
                leadingIcon = { Icon(if (item.marked) Icons.Filled.Flag else icon, contentDescription = null, modifier = Modifier.size(18.dp)) })
            if (chosen == item.file) {
                Line(R.string.rec_from, moment(item.startMs))
                Line(R.string.rec_to, item.endMs?.let { moment(it) } ?: "-")
                Line(R.string.rec_complete, Truth(item.complete))
                Line(R.string.rec_marked, Truth(item.marked))
                Text(item.file, style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.rec_download_studio), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (segments.items.size > shown || segments.next != null) {
            OutlinedButton(onClick = {
                if (segments.items.size <= shown) equipment.moreFiles()
                shown += SHOWN_FILES
            }) { Text(stringResource(R.string.rec_more)) }
        }
    }
}

@Composable
private fun Marks(equipment: EquipmentController) {
    var typed by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf<String?>(null) }
    Panel(stringResource(R.string.rec_marks), Icons.Filled.Flag) {
        if (equipment.marks.isEmpty()) Text(stringResource(R.string.rec_no_marks))
        equipment.marks.takeLast(SHOWN_FILES).reversed().forEach { mark -> Line(moment(mark.timeMs), mark.text + " (" + mark.source + ")") }
        if (equipment.mayMark()) {
            PlainField(typed, { typed = it.take(MARK_MAX) }, stringResource(R.string.rec_mark_text))
            IconButtonWords(Icons.Filled.BookmarkAdd, stringResource(R.string.rec_add_mark), typed.isNotBlank() && !equipment.busy, filled = true) {
                asking = typed.trim()
            }
        }
    }
    asking?.let { text ->
        Confirm(stringResource(R.string.rec_mark_confirm, text), {
            asking = null
            typed = ""
            equipment.addMark(text)
        }, { asking = null })
    }
}

@Composable
private fun BlackBoxPanel(equipment: EquipmentController) {
    val box = equipment.blackBox ?: return
    var asking by remember { mutableStateOf<Capture?>(null) }
    val tone = if (!box.enabled) Tone.IDLE else if (box.capturing || box.writeErrors > 0 || box.readable == false) Tone.BAD else Tone.GOOD
    Panel(stringResource(R.string.bb_title), Icons.Filled.Inventory2, tone) {
        if (!box.enabled) {
            Line(R.string.cont_state, stringResource(R.string.offer_off))
            Text(stringResource(R.string.bb_off_how), style = MaterialTheme.typography.bodySmall)
            return@Panel
        }
        if (box.capturing) Wrong(R.string.bb_capturing)
        if (box.readable == false) Wrong(R.string.bb_not_readable)
        if (box.writeErrors > 0) Text(stringResource(R.string.bb_write_errors, box.writeErrors), color = MaterialTheme.colorScheme.error)
        if (box.readable != false && box.captures.isEmpty()) Text(stringResource(R.string.bb_none))
    }
    if (!box.enabled) return
    box.captures.forEach { capture ->
        Panel(capture.cause.ifEmpty { stringResource(R.string.bb_unknown_cause) }, Icons.Filled.Inventory2,
            if (capture.complete == false) Tone.WARN else Tone.IDLE) {
            Line(R.string.bb_written, moment(capture.writtenAt))
            Line(R.string.bb_size, sizeText(capture.bytes))
            if (capture.complete == false) Text(stringResource(R.string.bb_incomplete))
            if (capture.kept) {
                AssistChip({}, { Text(stringResource(R.string.bb_kept)) },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) })
            }
            if (equipment.mayKeep()) {
                IconButtonWords(if (capture.kept) Icons.Filled.LockOpen else Icons.Filled.Lock,
                    stringResource(if (capture.kept) R.string.bb_release else R.string.bb_keep), !equipment.busy) { asking = capture }
            }
        }
    }
    asking?.let { capture ->
        Confirm(stringResource(if (capture.kept) R.string.bb_release_confirm else R.string.bb_keep_confirm, capture.id), {
            asking = null
            equipment.keepCapture(capture.id, !capture.kept)
        }, { asking = null })
    }
}

@Composable
internal fun RecorderPage(equipment: EquipmentController) {
    LaunchedEffect(equipment) {
        while (true) {
            equipment.refreshRecorder()
            delay(RECORDER_MS)
        }
    }
    Notices(equipment)
    Text(stringResource(R.string.rec_intro), style = MaterialTheme.typography.bodySmall)
    val recorder = equipment.recorder
    if (recorder != null) {
        RecorderStatus(recorder)
        if (recorder.enabled && recorder.link == "ok") {
            LaunchedEffect(equipment) { equipment.refreshFiles() }
            Files(equipment)
            Marks(equipment)
        }
    }
    BlackBoxPanel(equipment)
}

private fun actionName(action: String): Int? = when (action) {
    "read" -> R.string.act_read
    "acknowledge" -> R.string.act_acknowledge
    "configure" -> R.string.act_configure
    "inhibit" -> R.string.act_inhibit
    "clear_fault" -> R.string.act_clear_fault
    "audit" -> R.string.act_audit
    "simulate" -> R.string.act_simulate
    "programme" -> R.string.act_programme
    "administer" -> R.string.act_administer
    "arm" -> R.string.act_arm
    "transmit" -> R.string.act_transmit
    "level_ceiling" -> R.string.act_level_ceiling
    else -> null
}

private fun roleTitle(role: String): Int? = when (role) {
    "viewer" -> R.string.role_viewer
    "operator" -> R.string.role_operator
    "engineer" -> R.string.role_engineer
    "service" -> R.string.role_service
    "administrator" -> R.string.role_administrator
    "auditor" -> R.string.role_auditor
    else -> null
}

@Composable
private fun action(name: String): String = actionName(name)?.let { stringResource(it) } ?: name

@Composable
internal fun RolesPage(equipment: EquipmentController) {
    LaunchedEffect(equipment) { equipment.refreshRoles() }
    Notices(equipment)
    Text(stringResource(R.string.roles_intro), style = MaterialTheme.typography.bodySmall)
    val roles = equipment.roles
    if (roles == null) {
        OutlinedButton(onClick = { equipment.refreshRoles() }) { Text(stringResource(R.string.refresh)) }
        return
    }
    if (roles.changed.isNotEmpty()) {
        Text(stringResource(R.string.roles_changed, roles.changed.map { action(it) }.joinToString(", ")))
    }
    roles.roles.forEach { one ->
        Panel(roleTitle(one.role)?.let { stringResource(it) } ?: one.role, Icons.Filled.Person) {
            FillBar(fractionOf(one.permissions.size.toDouble(), roles.actions.size.toDouble()))
            Line(R.string.roles_may, "${one.permissions.size} / ${roles.actions.size}")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                one.permissions.forEach { name ->
                    AssistChip({}, { Text(action(name)) },
                        leadingIcon = { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) })
                }
            }
            Column {
                one.users.forEach { user ->
                    Line(user.actor, if (user.disabled) stringResource(R.string.roles_disabled) else "")
                }
            }
        }
    }
}

/** The plan of the additional carriers of RDS2: what it adds up to and each carrier. It is never sent. */
@Composable
internal fun Rds2Card(plan: Rds2) {
    if (!featureOn(Feature.RDS2)) return
    Panel(stringResource(R.string.rds2_title), Icons.Filled.GraphicEq) {
        Line(R.string.cont_state, stringResource(if (plan.on) R.string.output_on else R.string.offer_off))
        val total = "%.1f / %.1f kHz".format(Locale.getDefault(), plan.totalKhz, RDS2_TOTAL_MAX_KHZ)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            RingGauge(fractionOf(plan.totalKhz, RDS2_TOTAL_MAX_KHZ), total, stringResource(R.string.rds2_total), Tone.IDLE)
        }
        plan.carriers.forEach { carrier ->
            val level = if (plan.on) carrier.levelKhz else 0.0
            Line("%d · %.2f kHz".format(Locale.getDefault(), carrier.number, carrier.khz), "%.1f kHz".format(Locale.getDefault(), carrier.levelKhz))
            FillBar(fractionOf(level, RDS2_LEVEL_MAX_KHZ))
        }
        if (!plan.applied) Text(stringResource(R.string.rds2_not_sent, plan.capability), style = MaterialTheme.typography.bodySmall)
        Text(plan.order.joinToString("\n"), style = MaterialTheme.typography.labelSmall)
    }
}
