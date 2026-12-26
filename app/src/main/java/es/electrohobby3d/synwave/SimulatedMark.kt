// =============================================================================
// SYNWAVE - SimulatedMark.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Simulated data is said once: a discreet mark in the corner of every page while anything the application holds is simulated.
package es.electrohobby3d.synwave

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.electrohobby3d.synwave.model.Tone

/** Whether any reading that is held says it is simulated. */
internal fun simulatedShown(
    station: StationController,
    analyzer: AnalyzerController,
    records: RecordsController,
    editors: EditorsController,
    console: ConsoleController,
    equipment: EquipmentController,
    mux: MuxController,
): Boolean =
    station.station?.simulated == true ||
        station.readings.any { it.simulated } ||
        station.fm.any { it.simulated } ||
        station.dab.any { it.simulated } ||
        station.onAirChain?.let { it.enabled && it.simulated } == true ||
        station.ews?.simulated == true ||
        analyzer.summary?.simulated == true ||
        analyzer.fm?.simulated == true ||
        analyzer.mask?.simulated == true ||
        analyzer.limits.any { it.simulated } ||
        analyzer.campaigns?.runs?.any { it.simulated } == true ||
        records.series?.simulated == true ||
        records.report?.simulated == true ||
        records.preflight?.simulated == true ||
        records.nodes?.simulated == true ||
        editors.power?.simulated == true ||
        console.capabilities?.simulated == true ||
        console.ceiling?.simulated == true ||
        equipment.continuity?.let { it.enabled && it.simulated } == true ||
        equipment.blackBox?.captures?.any { it.simulated } == true ||
        editors.rds?.rds2?.let { it.on && it.simulated } == true ||
        mux.supervision?.simulated == true

@Composable
internal fun SimulatedMark() {
    val colour = toneColour(Tone.WARN)
    Row(
        Modifier.border(1.dp, colour, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Filled.Science, contentDescription = null, tint = colour, modifier = Modifier.size(12.dp))
        Text(stringResource(R.string.simulated_data), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
    }
}
