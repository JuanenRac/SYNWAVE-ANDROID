// =============================================================================
// SYNWAVE - AboutServerScreen.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// What runs in the unit this phone is connected to. Each part is asked apart: what a server or a role does not give is
// left out.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource

private val SOURCES = listOf("SYNWAVE-ANDROID", "SYNWAVE-SERVER", "SYNWAVE-CORE", "SYNWAVE-DOCS")

@Composable
internal fun AboutServer(console: ConsoleController, account: AccountController) {
    val updates = Right.SEE_UPDATES in account.rights
    LaunchedEffect(console, account.session) {
        console.refreshAbout()
        if (updates) account.refreshUpdates()
    }
    SettingsCard(stringResource(R.string.about_server), pageIcon(Page.SERVER)) {
        Text(stringResource(R.string.about_server_version, console.serverVersion ?: "-"))
        if (console.capabilities?.simulated == true) Text(stringResource(R.string.simulated_data))
        if (updates) account.updates?.programs?.forEach { program ->
            program.installed?.let { Text(stringResource(R.string.program_version, program.id, it)) }
        }
    }
    console.capabilities?.let { present ->
        SettingsCard(stringResource(R.string.about_services), pageIcon(Page.NODES)) {
            if (present.services.isEmpty()) Text(stringResource(R.string.not_available))
            present.services.forEach { Text(it) }
            Text(stringResource(R.string.page_spectrum) + ": " + stringResource(if (present.analyzer) R.string.answer_yes else R.string.answer_no))
            Text("PA: " + stringResource(if (present.pa) R.string.answer_yes else R.string.answer_no))
        }
    }
    console.links?.services?.takeIf { it.isNotEmpty() }?.let { units ->
        SettingsCard(stringResource(R.string.about_computer), pageIcon(Page.SYSTEM)) {
            units.forEach {
                val state = stringResource(
                    when (it.state) {
                        "running" -> R.string.service_running
                        "not_running" -> R.string.service_stopped
                        else -> R.string.state_unknown
                    },
                )
                Text(it.unit + ": " + state)
            }
        }
    }
    SettingsCard(stringResource(R.string.about_source), pageIcon(Page.ABOUT)) {
        SOURCES.forEach { Text("https://github.com/JuanenRac/$it") }
    }
}
