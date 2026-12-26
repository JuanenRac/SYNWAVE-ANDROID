// =============================================================================
// SYNWAVE - SystemPackagesCard.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Packages of the operating system: off until it is switched on here, and only for an administrator.
package es.electrohobby3d.synwave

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

private const val SHOWN_MAX = 40

@Composable
internal fun SystemPackagesCard(console: ConsoleController) {
    if (!console.administrator || !featureOn(Feature.SYSTEM_PACKAGES)) return
    val found = console.systemPackages
    LaunchedEffect(console) { console.refreshSystemPackages() }
    // While an order runs the page asks again by itself.
    LaunchedEffect(found?.pending) {
        while (found?.pending == true) {
            delay(5_000)
            console.refreshSystemPackages()
        }
    }
    var asking by remember { mutableStateOf(false) }
    SettingsCard(stringResource(R.string.sys_title), pageIcon(Page.UPDATES)) {
        Text(stringResource(R.string.sys_note), style = MaterialTheme.typography.bodySmall)
        if (found == null) return@SettingsCard
        if (!found.enabled) Text(stringResource(R.string.sys_off_server))
        else if (!found.available) Text(stringResource(R.string.sys_unavailable))
        if (!found.enabled || !found.available) return@SettingsCard
        OutlinedButton(enabled = !console.busy && !found.pending, onClick = { console.checkSystemPackages() }) { Text(stringResource(R.string.sys_check)) }
        if (found.pending) Text(stringResource(R.string.working))
        if (found.state == "failed") Text(stringResource(R.string.sys_failed, found.error), color = MaterialTheme.colorScheme.error)
        if (found.blocked.isNotEmpty()) Text(stringResource(R.string.sys_blocked), color = MaterialTheme.colorScheme.error)
        if (found.rebootRequired) Text(stringResource(R.string.sys_reboot), color = MaterialTheme.colorScheme.error)
        if (found.state == "done" && found.action == "list") {
            if (found.packages.isEmpty()) Text(stringResource(R.string.sys_none)) else Text(stringResource(R.string.sys_count, found.packages.size))
            found.packages.take(SHOWN_MAX).forEach { Text("${it.name}  ${it.from} > ${it.to}", style = MaterialTheme.typography.bodySmall) }
            if (found.packages.size > SHOWN_MAX) Text("+ ${found.packages.size - SHOWN_MAX}")
            if (found.packages.isNotEmpty() && !found.quiet) Text(stringResource(R.string.sys_not_quiet), color = MaterialTheme.colorScheme.error)
        }
        Button(enabled = !console.busy && found.canUpgrade, onClick = { asking = true }) {
            Text(stringResource(if (found.confirmation.isEmpty()) R.string.sys_upgrade else R.string.sys_upgrade_confirm))
        }
    }
    if (asking && found != null) {
        Confirm(stringResource(R.string.sys_ask, found.packages.size), {
            asking = false
            console.upgradeSystemPackages(found.digest)
        }, { asking = false })
    }
}
