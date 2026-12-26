// =============================================================================
// SYNWAVE - ConfigScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The configuration of the server, drawn from what the server answers. Only an administrator is given it.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun RemoteNotice(remote: RemoteController) {
    remote.notice?.let { Text(stringResource(noticeText(it), remote.detail)) }
    if (remote.busy) Text(stringResource(R.string.working))
}

private fun groupText(id: String): Int? = when (id) {
    "session" -> R.string.cfg_g_session
    "network" -> R.string.cfg_g_network
    "stations" -> R.string.cfg_g_stations
    "analyzer" -> R.string.cfg_g_analyzer
    "mqtt" -> R.string.cfg_g_mqtt
    "updates" -> R.string.cfg_g_updates
    "notices" -> R.string.cfg_g_notices
    "system" -> R.string.cfg_g_system
    else -> null
}

@Composable
internal fun ServerConfigPage(console: ConsoleController) {
    LaunchedEffect(console) { console.refreshConfig() }
    RemoteNotice(console)
    Text(stringResource(R.string.cfg_intro), style = MaterialTheme.typography.bodySmall)
    OutlinedButton(enabled = !console.busy, onClick = { console.refreshConfig() }) { Text(stringResource(R.string.refresh)) }
    SystemPackagesCard(console)
    val config = console.config ?: return
    var draft by remember(console.saved) { mutableStateOf<SettingDraft>(emptyMap()) }
    var asking by remember { mutableStateOf<String?>(null) }
    val may = console.administrator && featureOn(Feature.SERVER_CONFIG_EDIT)
    if (!featureOn(Feature.SERVER_CONFIG_EDIT)) Text(stringResource(R.string.changes_off), style = MaterialTheme.typography.bodySmall)
    if (config.restartPending) {
        Text(stringResource(R.string.cfg_pending))
        OutlinedButton(enabled = may && !console.busy, onClick = { asking = "restart" }) { Text(stringResource(R.string.cfg_restart)) }
    }
    config.groups.forEach { group ->
        SettingsCard(groupText(group.id)?.let { stringResource(it) } ?: group.id) {
            group.items.forEach { item ->
                androidx.compose.runtime.key(item.key) {
                    SettingField(item, draft, may) { typed -> draft = draft.typing(item, typed) }
                }
            }
        }
    }
    val body = settingsChangeBody(config, draft)
    if (draft.isNotEmpty()) {
        Text(stringResource(R.string.cfg_changes, draft.size))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = may && !console.busy && body != null, onClick = { asking = "save" }) { Text(stringResource(R.string.save)) }
            OutlinedButton(onClick = { draft = emptyMap() }) { Text(stringResource(R.string.discard)) }
        }
    }
    asking?.let { what ->
        Confirm(stringResource(if (what == "save") R.string.cfg_ask_save else R.string.cfg_ask_restart), {
            asking = null
            if (what == "restart") console.restart() else body?.let(console::saveConfig)
        }, { asking = null })
    }
}

@Composable
private fun said(value: String): String = when (value) {
    "true" -> stringResource(R.string.answer_yes)
    "false" -> stringResource(R.string.answer_no)
    "" -> stringResource(R.string.cfg_empty)
    else -> value
}

@Composable
private fun SettingField(item: ServerSetting, draft: SettingDraft, may: Boolean, type: (String?) -> Unit) {
    val words = SERVER_KEY_WORDS[item.key]
    val name = words?.let { stringResource(it.first) } ?: plainName(item.key)
    val touched = draft.containsKey(item.key)
    val typed = draft[item.key]
    val shown = if (!touched) item.value else typed ?: item.factory
    val editable = may && item.editable
    val unit = if (item.unit.isEmpty()) "" else " (${item.unit})"
    when (item.type) {
        "boolean" -> SwitchRow(name, "", shown == "true", editable) { type(it.toString()) }
        "choice" -> Choice(name, item.choices.map { it to it }, shown, editable) { type(it) }
        else -> if (editable) {
            PlainField(shown, { type(it.take(256)) }, name + unit)
        } else {
            Text("$name$unit: ${said(shown)}")
        }
    }
    words?.let { Text(stringResource(it.second), style = MaterialTheme.typography.bodySmall) }
    val facts = mutableListOf(
        stringResource(
            when (item.source) {
                "saved" -> R.string.cfg_saved
                "environment" -> R.string.cfg_environment
                else -> R.string.cfg_factory
            },
        ),
        stringResource(if (item.atRestart) R.string.cfg_at_restart else R.string.cfg_now),
        stringResource(R.string.cfg_default_is, said(item.factory)),
    )
    if (item.min != null && item.max != null) facts.add(stringResource(R.string.cfg_range, item.min.toString(), item.max.toString()))
    if (item.unit == "s") shown.toLongOrNull()?.takeIf { it >= 60 }?.let { facts.add("= " + spanText(it)) }
    Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
    if (!item.editable) Text(stringResource(R.string.cfg_read_only), style = MaterialTheme.typography.bodySmall)
    if (touched && typed != null && !settingFits(item, typed)) Text(stringResource(R.string.cfg_bad), color = MaterialTheme.colorScheme.error)
    if (touched) {
        TextButton(onClick = { type(item.value) }) { Text(stringResource(R.string.cfg_undo)) }
    } else if (editable && item.source == "saved") {
        TextButton(onClick = { type(null) }) { Text(stringResource(R.string.cfg_use_factory)) }
    }
}
