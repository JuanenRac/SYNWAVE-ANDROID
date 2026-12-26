// =============================================================================
// SYNWAVE - LockScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The screen that waits behind the lock of the phone, and the page with the switches of the lock and of the sections of the app.
package es.electrohobby3d.synwave

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.electrohobby3d.synwave.model.AuthResult
import es.electrohobby3d.synwave.model.LockAvailability
import es.electrohobby3d.synwave.model.LockGate
import es.electrohobby3d.synwave.model.LockSettings
import kotlinx.coroutines.launch

/** The lock of the run; null in a preview or a test. */
val LocalLockGate = compositionLocalOf<LockGate?> { null }

/** The screen over the whole application until the person is recognised. */
@Composable
fun LockScreen(gate: LockGate, onUnlocked: () -> Unit, onPasswordInstead: () -> Unit) {
    var failed by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val title = stringResource(R.string.lock_prompt_title)
    val subtitle = stringResource(R.string.lock_prompt_open)
    fun ask() {
        if (busy) return
        busy = true
        scope.launch {
            val result = gate.confirm(title, subtitle)
            busy = false
            failed = result is AuthResult.Failed
            reason = (result as? AuthResult.Failed)?.reason.orEmpty()
            if (result == AuthResult.Success || result == AuthResult.Unavailable) onUnlocked()
        }
    }
    LaunchedEffect(Unit) { ask() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SynwaveLogo(96)
        Text(stringResource(R.string.lock_screen_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(stringResource(R.string.lock_screen_text), textAlign = TextAlign.Center)
        if (failed) {
            Text(reason.ifBlank { stringResource(R.string.lock_failed) }, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
        Button(onClick = { ask() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.lock_unlock)) }
        OutlinedButton(onClick = onPasswordInstead, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.lock_password_instead)) }
        Text(stringResource(R.string.lock_password_note), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun SwitchRow(title: String, help: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (help.isNotEmpty()) Text(help, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, enabled = enabled, onCheckedChange = null)
    }
}

@Composable
internal fun SettingsCard(title: String, icon: ImageVector? = null, content: @Composable () -> Unit) {
    Raised(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (icon != null) IconBadge(icon, size = 36.dp)
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            content()
        }
    }
}

private fun graceText(seconds: Int): Int = when (seconds) {
    0 -> R.string.lock_grace_always
    30 -> R.string.lock_grace_30s
    120 -> R.string.lock_grace_2m
    else -> R.string.lock_grace_5m
}

/** The switches of the lock. Changing one asks the phone first, so it is known to work and to be the person. */
@Composable
fun LockCard(gate: LockGate) {
    var version by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val title = stringResource(R.string.lock_prompt_title)
    val subtitle = stringResource(R.string.lock_prompt_change)
    val availability = remember(version) { gate.availability() }
    val open = remember(version) { gate.settings.openApp }
    val sensitive = remember(version) { gate.settings.sensitive }
    val grace = remember(version) { gate.settings.graceSeconds }
    val usable = availability != LockAvailability.None

    fun change(apply: () -> Unit) {
        scope.launch {
            val result = gate.confirm(title, subtitle)
            failed = result is AuthResult.Failed
            if (result == AuthResult.Success) {
                apply()
                version++
            }
        }
    }
    SettingsCard(stringResource(R.string.lock_card_title), pageIcon(Page.APP)) {
        Text(
            stringResource(
                when (availability) {
                    LockAvailability.Biometric -> R.string.lock_has_biometric
                    LockAvailability.DeviceCredential -> R.string.lock_has_pin
                    LockAvailability.None -> R.string.lock_has_none
                },
            ),
            style = MaterialTheme.typography.bodySmall,
        )
        SwitchRow(stringResource(R.string.lock_open), stringResource(R.string.lock_open_help), open, usable) { on -> change { gate.settings.openApp = on } }
        SwitchRow(stringResource(R.string.lock_sensitive), stringResource(R.string.lock_sensitive_help), sensitive, usable) { on -> change { gate.settings.sensitive = on } }
        Text(stringResource(R.string.lock_grace))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LockSettings.GRACE_CHOICES.forEach { seconds ->
                FilterChip(
                    selected = grace == seconds,
                    enabled = usable,
                    onClick = { change { gate.settings.graceSeconds = seconds } },
                    label = { Text(stringResource(graceText(seconds))) },
                )
            }
        }
        if (failed) Text(stringResource(R.string.lock_failed), color = MaterialTheme.colorScheme.error)
    }
}
