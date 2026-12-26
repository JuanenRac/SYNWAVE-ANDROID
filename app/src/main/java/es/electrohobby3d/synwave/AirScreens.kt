// =============================================================================
// SYNWAVE - AirScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The broadcast page and the stop button. Arming and going on air ask first; stopping does not.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.Tone
import es.electrohobby3d.synwave.model.rfTone
import es.electrohobby3d.synwave.model.transmitterTone
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
private fun phaseWords(phase: Phase, detail: String = ""): String {
    val words = stringResource(
        when (phase) {
            Phase.REQUESTED -> R.string.phase_requested
            Phase.CONFIRMED -> R.string.phase_confirmed
            Phase.UNCONFIRMED -> R.string.phase_unconfirmed
            Phase.REFUSED -> R.string.phase_refused
        },
    )
    return if (detail.isEmpty()) words else "$words ($detail)"
}

@Composable
private fun destinationWords(destination: String): String = when (destination) {
    Destination.LOAD.name -> stringResource(R.string.dest_load)
    Destination.ANTENNA.name -> stringResource(R.string.dest_antenna)
    else -> destination
}

/** The station, and whether the screen behind a question has the stop button. */
class StopOffer(val station: StationController, val shown: Boolean)

val LocalStopOffer = compositionLocalOf<StopOffer?> { null }

/**
 * The text of a question, with the stop button under it when the screen behind has one: a question covers that screen.
 * Stopping answers the question with [onNo]. The text scrolls, so the button is never pushed out.
 */
@Composable
fun QuestionBody(text: String, onNo: () -> Unit) {
    val offer = LocalStopOffer.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { Text(text) }
        if (offer != null && offer.shown) StopBar(offer.station) { offer.station.stopInsteadOf(onNo) }
    }
}

/** Every screen, with the stop button under it when [shown]: the screen gets less room, nothing is covered. */
@Composable
fun StopFrame(station: StationController, shown: Boolean, screen: @Composable () -> Unit) {
    val below = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
    val around = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    Column(modifier = Modifier.fillMaxSize()) {
        // The bar takes the bottom inset, so the screen above does not leave it free a second time.
        Box(modifier = Modifier.weight(1f).fillMaxWidth().then(if (shown) Modifier.consumeWindowInsets(below) else Modifier)) {
            CompositionLocalProvider(LocalStopOffer provides StopOffer(station, shown)) { screen() }
        }
        if (shown) {
            Column(modifier = Modifier.fillMaxWidth().windowInsetsPadding(around).padding(horizontal = 16.dp, vertical = 8.dp)) { StopBar(station) }
        }
    }
}

/** Fixed under the page: it does not scroll away, and it does not wait for another order or for a fresh reading. */
@Composable
fun StopBar(station: StationController, onStop: () -> Unit = station::stopEmission) {
    if (!station.mayStop) Text(stringResource(R.string.air_stop_sign_in), modifier = Modifier.fillMaxWidth())
    Button(
        onClick = onStop,
        enabled = station.mayStop,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
    ) { Text(stringResource(R.string.air_stop), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
    station.stopPhase?.let { Text(stringResource(R.string.air_stop_request) + ": " + phaseWords(it), modifier = Modifier.fillMaxWidth()) }
}

@Composable
internal fun BroadcastBody(station: StationController, fresh: Boolean) {
    val state = station.station ?: return
    val air = station.air
    var destination by remember { mutableStateOf(Destination.LOAD) }
    var arming by remember { mutableStateOf<Destination?>(null) }
    // The arming as it was when the person asked to go on air: that one is confirmed, or none.
    var activating by remember { mutableStateOf<Arming?>(null) }

    Text(stringResource(R.string.air_note), modifier = Modifier.fillMaxWidth())
    if (unitHas("fm")) {
        AirChainCard(station.onAirChain, fresh)
        station.onAirChain?.supervision?.let { SupervisionCard(it, fresh) }
    }
    val words = if (fresh && air.state.isNotEmpty()) said("cst", air.state) else stringResource(R.string.state_unknown)
    Pairs(
        listOf(
            Triple(R.string.air_state, words, if (fresh && air.state.isNotEmpty()) transmitterTone(air.state) else Tone.IDLE),
            Triple(R.string.rf_condition, said("rf", if (fresh) state.rfCondition else "UNKNOWN"), if (fresh) rfTone(state.rfCondition) else Tone.IDLE),
        ),
    ) { (label, value, tone), place -> StateTile(pageIcon(Page.BROADCAST), stringResource(label), value, tone, place) }
    if (fresh && state.blockers.isNotEmpty()) {
        val words = state.blockers.map { said("cond", it) }
        Line(R.string.blockers, words.joinToString(", "))
    }
    station.lastOrder?.let {
        val label = if (it.kind == OrderKind.ARM) R.string.air_arm_request else R.string.air_activate_request
        // A confirmation is only repeated while the reading behind it is recent.
        val phase = if (!fresh && it.phase == Phase.CONFIRMED) Phase.UNCONFIRMED else it.phase
        Line(label, phaseWords(phase, it.detail))
    }
    if (station.stopPhase == null) air.stop?.let { Line(R.string.air_stop_request, phaseWords(if (fresh) it else Phase.UNCONFIRMED)) }
    if (!station.may(ARM) && !station.may(TRANSMIT)) {
        Text(stringResource(R.string.air_no_permission), modifier = Modifier.fillMaxWidth())
        return
    }
    if (!station.armOffered) Text(stringResource(R.string.air_arm_off), modifier = Modifier.fillMaxWidth())

    if (station.may(ARM)) {
        Heading(R.string.air_destination)
        Destination.entries.forEach { choice ->
            val chosen = destination == choice
            Raised(Modifier.fillMaxWidth(), tint = MaterialTheme.colorScheme.primary.takeIf { chosen }) {
                Row(
                    modifier = Modifier.fillMaxWidth().selectable(selected = chosen, role = Role.RadioButton) { destination = choice }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RadioButton(selected = chosen, onClick = null, modifier = Modifier.padding(8.dp))
                    IconBadge(pageIcon(if (choice == Destination.ANTENNA) Page.RECEPTION else Page.POWER))
                    Text(destinationWords(choice.name), modifier = Modifier.weight(1f))
                }
            }
        }
        Button(enabled = fresh && station.canArm(), onClick = { arming = destination }) { Text(stringResource(R.string.air_arm)) }
    }

    val current = air.arming?.takeIf { fresh }
    if (current != null) {
        val warnings = current.warnings.joinToString(", ").ifEmpty { stringResource(R.string.air_no_warnings) }
        Heading(R.string.air_summary)
        Line(R.string.air_destination, destinationWords(current.destination))
        Text(stringResource(R.string.air_warnings, warnings), modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.air_expires, current.expiresAt), modifier = Modifier.fillMaxWidth())
        if (station.may(TRANSMIT)) {
            Button(enabled = station.canActivate(current), onClick = { activating = current }) { Text(stringResource(R.string.air_activate)) }
        }
    }

    arming?.let { chosen ->
        Confirm(stringResource(R.string.air_arm_confirm, destinationWords(chosen.name)), {
            arming = null
            station.requestArm(chosen)
        }, { arming = null })
    }
    val chosen = activating ?: return
    // Gone, replaced or grown old: the question goes with it.
    if (current?.id != chosen.id || current.digest != chosen.digest) {
        activating = null
        return
    }
    val warnings = chosen.warnings.joinToString(", ").ifEmpty { stringResource(R.string.air_no_warnings) }
    Confirm(stringResource(R.string.air_activate_confirm, destinationWords(chosen.destination), warnings), {
        activating = null
        station.requestActivate(chosen)
    }, { activating = null })
}
