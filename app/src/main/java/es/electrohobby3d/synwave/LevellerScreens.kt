// =============================================================================
// SYNWAVE - LevellerScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The loudness leveller of the multiplex and of each streaming station: which one is in use and, with the switch of this
// phone on, its choice.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource

@Composable
internal fun levellerName(kind: String): String = when (kind) {
    "synwave" -> stringResource(R.string.leveller_synwave)
    "loudnorm" -> "FFmpeg loudnorm"
    else -> kind
}

/** The leveller of [station], or of the whole multiplex when it is null. */
@Composable
internal fun LevellerLines(controller: StationController, view: StationsView, station: StreamStation?) {
    val offered = view.report?.levellers ?: return
    val asked = station?.leveller ?: offered.general
    if (station != null && station.levellerInUse.isNotEmpty()) Line(R.string.leveller_in_use, levellerName(station.levellerInUse))
    val may = controller.allows(Feature.STATION_LEVELLER) && controller.mayChangeStations() && view.mayEdit
    val whole = stringResource(R.string.leveller_service)
    if (!may) {
        if (station == null) Line(R.string.leveller_title, if (asked.isEmpty()) whole else levellerName(asked))
        return
    }
    val missing = stringResource(R.string.encoder_missing)
    val first = if (station == null) whole else stringResource(R.string.leveller_general)
    val options = listOf("" to first) + offered.choices(asked).map {
        it to levellerName(it) + if (it in offered.missing) " ($missing)" else ""
    }
    var asking by remember { mutableStateOf<String?>(null) }
    Choice(stringResource(R.string.leveller_title), options, asked, controller.stationsFresh() && !controller.busy) {
        if (it != asked) asking = it
    }
    asking?.let { chosen ->
        val question = if (station == null) {
            stringResource(R.string.leveller_confirm_all)
        } else {
            stringResource(R.string.leveller_confirm, station.name)
        }
        Confirm(question, {
            asking = null
            controller.saveLeveller(station?.id, chosen)
        }, { asking = null })
    }
}
