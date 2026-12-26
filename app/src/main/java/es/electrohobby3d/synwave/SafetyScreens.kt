// =============================================================================
// SYNWAVE - SafetyScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The ceiling of the output level and the channels that tell of alarms.
package es.electrohobby3d.synwave

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Webhook
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import es.electrohobby3d.synwave.model.*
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

private const val PERIOD_MS = 5_000L

/** The ceiling in force and, with its permission, a change confirmed by a person. The server only takes it with the RF off. */
@Composable
internal fun CeilingCard(console: ConsoleController) {
    LaunchedEffect(console) {
        while (true) {
            console.refreshCeiling()
            delay(PERIOD_MS)
        }
    }
    val ceiling = console.ceiling ?: return
    RemoteNotice(console)
    var typed by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf<Pair<Double?, Double>?>(null) }
    SettingsCard(stringResource(R.string.ceiling_title), pageIcon(Page.POWER)) {
        Text(stringResource(R.string.ceiling_intro), style = MaterialTheme.typography.bodySmall)
        Text(ceiling.level?.let { "$it dBm" } ?: stringResource(R.string.ceiling_none), style = MaterialTheme.typography.headlineSmall)
        if (ceiling.setBy.isNotEmpty()) Text(ceiling.setBy + " " + ceiling.setAt)
        if (!featureOn(Feature.CEILING_EDIT)) {
            Text(stringResource(R.string.changes_off), style = MaterialTheme.typography.bodySmall)
        } else if (!console.may(LEVEL_CEILING)) {
            Text(stringResource(R.string.ceiling_no_right), style = MaterialTheme.typography.bodySmall)
        } else {
            PlainField(typed, { typed = it.take(7) }, stringResource(R.string.ceiling_new))
            val to = parseCeiling(typed)
            Button(enabled = !console.busy && to != null && to != ceiling.level, onClick = { to?.let { asking = ceiling.level to it } }) {
                Text(stringResource(R.string.save))
            }
        }
    }
    asking?.let { (from, to) ->
        val old = from?.let { "$it dBm" } ?: stringResource(R.string.ceiling_none)
        Confirm(stringResource(R.string.ceiling_confirm, old, "$to dBm"), {
            asking = null
            typed = ""
            console.saveCeiling(from, to)
        }, { asking = null })
    }
}

/** The licensed limit of the output level, on the page of the power timetable. */
@Composable
internal fun LimitCard(editors: EditorsController, doc: PowerDoc) {
    if (!featureOn(Feature.CEILING_EDIT) || !editors.may(LEVEL_CEILING)) return
    var typed by remember(doc.revision) { mutableStateOf(doc.limitDb?.toString().orEmpty()) }
    var asking by remember { mutableStateOf(false) }
    SettingsCard(stringResource(R.string.limit_title), pageIcon(Page.SERVER_CONFIG)) {
        PlainField(typed, { typed = it.take(6) }, stringResource(R.string.limit_new))
        Button(enabled = !editors.busy && limitBody(doc.revision, typed) != null, onClick = { asking = true }) {
            Text(stringResource(R.string.save))
        }
    }
    if (asking) {
        Confirm(stringResource(R.string.limit_confirm, typed.ifBlank { "-" }), {
            asking = false
            editors.saveLimit(doc.revision, typed)
        }, { asking = false })
    }
}

private fun channelIcon(id: String): ImageVector = when (id) {
    "email" -> Icons.Filled.Email
    "telegram" -> Icons.Filled.Send
    "webhook" -> Icons.Filled.Webhook
    "syslog" -> Icons.Filled.Dns
    else -> Icons.Filled.NotificationsActive
}

private fun channelName(id: String): String = when (id) {
    "webhook" -> "Webhook"
    "syslog" -> "Syslog"
    "email" -> "E-mail"
    "telegram" -> "Telegram"
    else -> id
}

/** The channels of the alarms: set on the unit; from here an administrator can only queue a test notice. */
@Composable
internal fun NoticesPage(console: ConsoleController) {
    LaunchedEffect(console) {
        while (true) {
            console.refreshNotices()
            delay(PERIOD_MS)
        }
    }
    RemoteNotice(console)
    Text(stringResource(R.string.notices_intro), style = MaterialTheme.typography.bodySmall)
    val notices = console.notices ?: return
    var asking by remember { mutableStateOf<String?>(null) }
    Text(stringResource(R.string.notices_severity, said("sev", notices.minSeverity)))
    Text(
        if (notices.escalateMinutes > 0) stringResource(R.string.notices_escalate, notices.escalateMinutes)
        else stringResource(R.string.notices_no_escalation),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val on = notices.channels.count { it.enabled }
        val failing = notices.channels.count { it.enabled && it.failing }
        StateTile(Icons.Filled.NotificationsActive, stringResource(R.string.notices_on), "$on / ${notices.channels.size}",
            if (on > 0) Tone.GOOD else Tone.IDLE, Modifier.weight(1f))
        StateTile(toneIcon(Tone.BAD), stringResource(R.string.notices_failing), failing.toString(), if (failing > 0) Tone.BAD else Tone.IDLE, Modifier.weight(1f))
    }
    notices.channels.forEach { channel ->
        SettingsCard(channelName(channel.id), channelIcon(channel.id)) {
            val state = when {
                !channel.enabled -> R.string.link_off
                channel.failing -> R.string.notices_failing
                channel.lastError.isNotEmpty() -> R.string.notices_retrying
                else -> R.string.notices_on
            }
            Text(stringResource(state), color = if (channel.failing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            // A channel that is off has no figures: zeros would read as measured.
            if (channel.enabled) {
                Text(stringResource(R.string.notices_counts, channel.waiting, channel.sent, channel.dropped))
                if (channel.lastSent.isNotEmpty()) Text(stringResource(R.string.notices_last_sent, channel.lastSent))
                if (channel.lastError.isNotEmpty()) Text(stringResource(R.string.notices_last_error, channel.lastError))
                if (featureOn(Feature.NOTICE_TEST) && console.may(ADMINISTER)) {
                    OutlinedButton(enabled = !console.busy, onClick = { asking = channel.id }) { Text(stringResource(R.string.notices_test)) }
                }
            }
        }
    }
    if (!featureOn(Feature.NOTICE_TEST)) Text(stringResource(R.string.changes_off), style = MaterialTheme.typography.bodySmall)
    asking?.let { id ->
        Confirm(stringResource(R.string.notices_test_confirm, channelName(id)), {
            asking = null
            console.testNotice(id)
        }, { asking = null })
    }
}
