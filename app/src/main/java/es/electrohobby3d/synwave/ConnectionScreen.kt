// =============================================================================
// SYNWAVE - ConnectionScreen.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
    Failure.DOWNGRADE -> R.string.failure_downgrade
}

private fun pathText(path: Path): Int = if (path == Path.ETHERNET) R.string.path_ethernet else R.string.path_screen_wifi

private fun choiceText(choice: PathChoice): Int = when (choice) {
    PathChoice.AUTO -> R.string.path_auto
    PathChoice.ETHERNET -> R.string.path_ethernet
    PathChoice.SCREEN_WIFI -> R.string.path_screen_wifi
}

private fun muteText(mute: Mute): Int = when (mute) {
    Mute.REQUESTED -> R.string.mute_requested
    Mute.CONFIRMED -> R.string.mute_confirmed
    Mute.UNCONFIRMED -> R.string.mute_unconfirmed
    Mute.NO_REPORT -> R.string.mute_no_report
    Mute.NO_TOKEN -> R.string.mute_no_token
    Mute.REFUSED -> R.string.mute_refused
    Mute.UNKNOWN -> R.string.mute_unknown
}

@Composable
fun ConnectionScreen(
    view: LinkView,
    book: ProfileBook,
    account: AccountController,
    localNetworkDenied: Boolean,
    theme: String,
    onTheme: (String) -> Unit,
    onBook: (ProfileBook) -> Unit,
    onOpen: (Page) -> Unit,
) {
    val saved = settingsOf(book.current)
    var ethernet by rememberSaveable(book.active, book.profiles.size) { mutableStateOf(saved.ethernetAddress) }
    var screenWifi by rememberSaveable(book.active, book.profiles.size) { mutableStateOf(saved.screenWifiAddress) }
    var fingerprint by rememberSaveable(book.active, book.profiles.size) { mutableStateOf(saved.fingerprint) }
    var choice by rememberSaveable(book.active, book.profiles.size) { mutableStateOf(saved.choice) }
    var name by rememberSaveable(book.active, book.profiles.size) { mutableStateOf(book.current.name) }
    // Not saveable on purpose: the token stays out of the saved state of the activity.
    var token by remember { mutableStateOf(SessionToken.value) }

    val ethernetWrong = ethernet.isNotBlank() && parseAddress(ethernet) == null
    val screenWifiWrong = screenWifi.isNotBlank() && parseAddress(screenWifi) == null
    val fingerprintWrong = fingerprint.isNotBlank() && parseFingerprint(fingerprint) == null
    val tokenWrong = token.isNotBlank() && !isToken(token.trim())
    val plain = listOf(ethernet, screenWifi).mapNotNull(::parseAddress).filter { !it.secure }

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
        if (view.connection != Connection.NOT_CONFIGURED) {
            Text(
                stringResource(R.string.mute_state, stringResource(muteText(view.mute))),
                color = if (view.mute == Mute.CONFIRMED) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                // Not told by colour alone: the words say it, and anything but a confirmation is also heavier.
                fontWeight = if (view.mute == Mute.CONFIRMED) FontWeight.Normal else FontWeight.Bold,
            )
        }

        AddressField(ethernet, { ethernet = it }, R.string.ethernet_address, ethernetWrong, R.string.address_wrong)
        AddressField(screenWifi, { screenWifi = it }, R.string.screen_wifi_address, screenWifiWrong, R.string.address_wrong)
        AddressField(fingerprint, { fingerprint = it }, R.string.fingerprint, fingerprintWrong, R.string.fingerprint_wrong)
        if (parseAddress(screenWifi)?.secure == true && fingerprint.isBlank()) Text(stringResource(R.string.fingerprint_needed))
        if (plain.isNotEmpty()) Text(stringResource(if (fingerprint.isBlank()) R.string.plain_http_warning else R.string.plain_http_fingerprint), color = MaterialTheme.colorScheme.error)

        SecretField(token, { token = it }, stringResource(R.string.token), stringResource(if (tokenWrong) R.string.token_wrong else R.string.token_hint), tokenWrong)

        PathChoice.entries.forEach { option ->
            Row(
                modifier = Modifier.fillMaxWidth().selectable(selected = choice == option, role = Role.RadioButton) { choice = option },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = choice == option, onClick = null, modifier = Modifier.padding(12.dp))
                Text(stringResource(choiceText(option)))
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(PROFILE_NAME_MAX) },
            label = { Text(stringResource(R.string.profile_name)) },
            colors = fieldColours(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            enabled = !ethernetWrong && !screenWifiWrong && !fingerprintWrong && !tokenWrong,
            onClick = {
                SessionToken.value = token.trim()
                onBook(book.update(profileOf(name, ServerSettings(ethernet.trim(), screenWifi.trim(), fingerprint.trim(), choice))))
            },
        ) { Text(stringResource(R.string.save)) }
        ProfileRow(book, onBook)
        Menu(account, account.session != null || (SessionToken.value.isNotEmpty() && endpoints(saved).isNotEmpty()), onOpen)
        ThemePicker(theme, onTheme)
    }
}

/** The accent of a theme is enough for lines, not for the small text of a label: that one takes the colour of the text. */
@Composable
private fun fieldColours() = OutlinedTextFieldDefaults.colors(focusedLabelColor = MaterialTheme.colorScheme.onSurface)

@Composable
private fun ThemePicker(chosen: String, onTheme: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val name = THEMES.firstOrNull { it.id == chosen }?.label ?: R.string.theme_auto
    Box {
        OutlinedButton(
            onClick = { open = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        ) { Text(stringResource(R.string.theme) + ": " + stringResource(name)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val options = listOf(THEME_AUTO to R.string.theme_auto) + THEMES.map { it.id to it.label }
            options.forEach { (id, label) ->
                DropdownMenuItem(
                    // The chosen one carries a mark, not only a colour.
                    text = { Text((if (id == chosen) "\u2713 " else "") + stringResource(label)) },
                    onClick = {
                        open = false
                        onTheme(id)
                    },
                )
            }
        }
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
        colors = fieldColours(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
}
