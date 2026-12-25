// =============================================================================
// SYNWAVE - EncoderScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The encoder and the DAB language of one streaming station. Only what the station service publishes is offered.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
private fun Said(text: String, error: Boolean = false) {
    Text(text, modifier = Modifier.fillMaxWidth(), color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
}

/** A button that opens a list; the chosen one is marked, not only coloured. */
@Composable
internal fun <T> Choice(label: String, options: List<Pair<T, String>>, chosen: T, enabled: Boolean = true, onChoose: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(enabled = enabled, onClick = { open = true }) {
            Text(label + ": " + (options.firstOrNull { it.first == chosen }?.second ?: chosen.toString()))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 420.dp)) {
            options.forEach { (value, name) ->
                DropdownMenuItem(text = { Text((if (value == chosen) "\u2713 " else "") + name) }, onClick = {
                    open = false
                    onChoose(value)
                })
            }
        }
    }
}

/** The language and the encoder of a station, on its card, and the button that changes them. */
@Composable
internal fun CodingLines(controller: StationController, view: StationsView, station: StreamStation) {
    val report = view.report ?: return
    station.language?.let { Line(R.string.station_language, dabLanguageName(it, currentLocale())) }
    if (station.encoderInUse.isNotEmpty()) Line(R.string.encoder_in_use, encoderName(station.encoderInUse))
    val mayCode = controller.allows(Feature.STATION_ENCODER) && externalOf(station.externalEncoder).off
    val mayLanguage = controller.allows(Feature.STATION_LANGUAGE) && station.language != null
    if (!controller.mayChangeStations() || !view.mayEdit || (!mayCode && !mayLanguage)) return
    val drafts = LocalDrafts.current
    TextButton(
        enabled = controller.stationsFresh() && !controller.busy,
        onClick = { drafts.open = Draft.Coding(station, report.encoders, station.encoder, station.psyModel, station.language) },
    ) { Text(stringResource(R.string.coding_edit)) }
}

@Composable
private fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
internal fun CodingEditor(controller: StationController, draft: Draft.Coding, onChange: (Draft) -> Unit, onClose: () -> Unit) {
    val station = draft.station
    val offered = draft.encoders
    var asking by remember { mutableStateOf<String?>(null) }
    Heading(stringResource(R.string.coding_title) + " · " + station.name)
    if (controller.allows(Feature.STATION_ENCODER) && externalOf(station.externalEncoder).off) {
        val installed = offered.installed
        if (installed == null) {
            Said(stringResource(R.string.encoder_not_published, encoderName(offered.general)))
        } else {
            val missing = stringResource(R.string.encoder_missing)
            val general = stringResource(R.string.encoder_general, encoderName(offered.general))
            val options = listOf("" to general) +
                STATION_ENCODERS.map { it to encoderName(it) + if (installed[it] == true) "" else " ($missing)" }
            Choice(stringResource(R.string.encoder_choose), options, draft.encoder) { onChange(draft.copy(encoder = it)) }
            val problem = offered.problem(draft.encoder, station.codec, station.channelMode, station.bitrateKbps?.toIntOrNull())
            when (problem) {
                EncoderProblem.NOT_INSTALLED -> Said(stringResource(R.string.encoder_not_installed), true)
                EncoderProblem.BIT_RATE -> Said(stringResource(R.string.encoder_bad_rate, station.bitrateKbps ?: "-"), true)
                null -> Unit
            }
            val models = offered.psyFor(draft.encoder, station.codec)
            if (models.isNotEmpty()) {
                val names = listOf("" to stringResource(R.string.psy_default)) + models.map { it to psyName(it) }
                Choice(stringResource(R.string.psy_model), names, draft.psyModel) { onChange(draft.copy(psyModel = it)) }
            }
            offered.capabilities.forEach { one ->
                Said(one.name + ": " + if (!one.installed) missing else one.modes.entries.joinToString("; ") { (codec, modes) ->
                    codec.uppercase(Locale.ROOT) + " " + modes.values.flatten().let { rates ->
                        if (rates.isEmpty()) "-" else "${rates.min()}-${rates.max()} kbit/s"
                    }
                })
            }
            Button(
                enabled = controller.stationsFresh() && !controller.busy && problem != EncoderProblem.NOT_INSTALLED &&
                    (draft.encoder != station.encoder || draft.psyModel != station.psyModel),
                onClick = { asking = "encoder" },
            ) { Text(stringResource(R.string.encoder_save)) }
        }
    }
    val language = draft.language
    if (controller.allows(Feature.STATION_LANGUAGE) && language != null) {
        val locale = currentLocale()
        val languages = remember(locale) { dabLanguagesByName(locale) }
        Choice(stringResource(R.string.station_language), languages, language) { onChange(draft.copy(language = it)) }
        Button(
            enabled = controller.stationsFresh() && !controller.busy && language != station.language,
            onClick = { asking = "language" },
        ) { Text(stringResource(R.string.language_save)) }
    }
    TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) }
    asking?.let { what ->
        val question = stringResource(if (what == "encoder") R.string.encoder_confirm else R.string.language_confirm, station.name)
        Confirm(question, {
            asking = null
            if (what == "encoder") {
                controller.saveEncoder(station.id, draft.encoder, draft.psyModel)
            } else {
                draft.language?.let { controller.saveLanguage(station.id, it) }
            }
            onClose()
        }, { asking = null })
    }
}

@Composable
private fun psyName(model: String): String = stringResource(
    when (model) {
        "improved" -> R.string.psy_improved
        "classic" -> R.string.psy_classic
        else -> R.string.psy_tuned
    },
)
