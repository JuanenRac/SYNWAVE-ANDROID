// =============================================================================
// SYNWAVE - OutputScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The overview of all outputs: 8 FM stations and 4 DAB multiplexes, each switched after a confirmation.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.model.shows
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

@Composable
fun AllOutputs(station: StationController, fresh: Boolean) {
    val unit = LocalUnit.current
    val outputs = station.outputs.filter { shows(unit, it.band) }
    if (outputs.isEmpty()) return
    var asked by remember { mutableStateOf<Output?>(null) }
    Heading(R.string.outputs_title)
    Text(stringResource(R.string.outputs_note), style = MaterialTheme.typography.bodySmall)
    outputs.forEach { output ->
        val title = stringResource(if (output.band == "fm") R.string.fm_channel else R.string.dab_channel, output.channel)
        val tune = if (output.band == "fm") output.tune?.toLongOrNull()?.let { "%.2f MHz".format(it / 1e6) } else output.tune
        val words = listOfNotNull(tune, output.name).joinToString(" · ")
        SwitchRow(title, words, output.enabled, fresh && !station.busy && station.may(CONFIGURE)) { asked = output }
    }
    asked?.let { output ->
        val title = stringResource(if (output.band == "fm") R.string.fm_channel else R.string.dab_channel, output.channel)
        Confirm(stringResource(R.string.outputs_confirm, title), {
            asked = null
            station.switchOutput(output)
        }, { asked = null })
    }
}
