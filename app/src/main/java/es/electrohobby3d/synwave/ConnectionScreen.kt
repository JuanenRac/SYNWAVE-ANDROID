// =============================================================================
// SYNWAVE - ConnectionScreen.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private fun stateText(connection: Connection): Int = when (connection) {
    Connection.NOT_CONFIGURED -> R.string.not_configured
    Connection.CONNECTING -> R.string.connecting
    Connection.CONNECTED -> R.string.connected
    Connection.STALE -> R.string.stale
    Connection.NOT_CONNECTED -> R.string.not_connected
}

private fun failureText(failure: Failure): Int = when (failure) {
    Failure.UNREACHABLE -> R.string.failure_unreachable
    Failure.CERTIFICATE -> R.string.failure_certificate
    Failure.NOT_SYNWAVE -> R.string.failure_not_synwave
    Failure.NO_WIFI -> R.string.failure_no_wifi
}

private fun pathText(path: Path): Int = if (path == Path.ETHERNET) R.string.path_ethernet else R.string.path_screen_wifi

private fun choiceText(choice: PathChoice): Int = when (choice) {
    PathChoice.AUTO -> R.string.path_auto
    PathChoice.ETHERNET -> R.string.path_ethernet
    PathChoice.SCREEN_WIFI -> R.string.path_screen_wifi
}

@Composable
fun ConnectionScreen(view: LinkView, saved: ServerSettings, localNetworkDenied: Boolean, onSave: (ServerSettings) -> Unit) {
    var ethernet by rememberSaveable { mutableStateOf(saved.ethernetAddress) }
    var screenWifi by rememberSaveable { mutableStateOf(saved.screenWifiAddress) }
    var fingerprint by rememberSaveable { mutableStateOf(saved.fingerprint) }
    var choice by rememberSaveable { mutableStateOf(saved.choice) }

    val ethernetWrong = ethernet.isNotBlank() && parseAddress(ethernet) == null
    val screenWifiWrong = screenWifi.isNotBlank() && parseAddress(screenWifi) == null
    val fingerprintWrong = fingerprint.isNotBlank() && parseFingerprint(fingerprint) == null

    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("SYNWAVE", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(stateText(view.connection)), style = MaterialTheme.typography.titleLarge)
        view.failure?.let { Text(stringResource(failureText(it))) }
        if (localNetworkDenied) Text(stringResource(R.string.local_network_denied))
        val path = view.path
        val age = view.ageMs
        if (path != null && age != null) {
            Text(stringResource(R.string.last_answer, age / 1000, stringResource(pathText(path)), view.version.orEmpty()))
        }

        AddressField(ethernet, { ethernet = it }, R.string.ethernet_address, ethernetWrong, R.string.address_wrong)
        AddressField(screenWifi, { screenWifi = it }, R.string.screen_wifi_address, screenWifiWrong, R.string.address_wrong)
        AddressField(fingerprint, { fingerprint = it }, R.string.fingerprint, fingerprintWrong, R.string.fingerprint_wrong)
        if (screenWifi.isNotBlank() && fingerprint.isBlank()) Text(stringResource(R.string.fingerprint_needed))

        PathChoice.entries.forEach { option ->
            Row(
                modifier = Modifier.fillMaxWidth().selectable(selected = choice == option, role = Role.RadioButton) { choice = option },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = choice == option, onClick = null, modifier = Modifier.padding(12.dp))
                Text(stringResource(choiceText(option)))
            }
        }
        Button(
            enabled = !ethernetWrong && !screenWifiWrong && !fingerprintWrong,
            onClick = { onSave(ServerSettings(ethernet.trim(), screenWifi.trim(), fingerprint.trim(), choice)) },
        ) { Text(stringResource(R.string.save)) }
    }
}

@Composable
private fun AddressField(value: String, onChange: (String) -> Unit, label: Int, wrong: Boolean, error: Int) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        supportingText = if (wrong) ({ Text(stringResource(error)) }) else null,
        isError = wrong,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
}
