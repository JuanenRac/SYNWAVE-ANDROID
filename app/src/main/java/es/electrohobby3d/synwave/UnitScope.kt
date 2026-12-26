// =============================================================================
// SYNWAVE - UnitScope.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// What the profile of the unit leaves on the screen. It hides pages and blocks and removes nothing; the stop button and
// the air page are never hidden. Without a profile everything is shown.
package es.electrohobby3d.synwave

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.res.stringResource
import es.electrohobby3d.synwave.model.UnitProfile
import es.electrohobby3d.synwave.model.shows

val LocalUnit = compositionLocalOf<UnitProfile?> { null }

@Composable
internal fun unitHas(feature: String): Boolean = shows(LocalUnit.current, feature)

/** The function of the unit a page belongs to; null for a page every unit has. */
internal fun pageFeature(page: Page): String? = when (page) {
    Page.RDS -> "rds"
    Page.STATIONS -> "dab_streaming"
    Page.RECEPTION -> "eti_edi"
    Page.MUX -> "dab_multiplex"
    else -> null
}

internal fun pageShown(profile: UnitProfile?, page: Page): Boolean = shows(profile, pageFeature(page))

/** The unit as the factory fixed it; nothing while it has the default profile or none that can be read. */
@Composable
internal fun UnitCard() {
    val unit = LocalUnit.current ?: return
    if (unit.source != "factory") return
    val power = unit.power
    SettingsCard(stringResource(R.string.unit_title), Icons.Filled.Memory) {
        Line(R.string.unit_purpose, unit.purpose?.replace("_", " + ") ?: "-")
        unit.dacModule?.let { Line(R.string.unit_dac, it) }
        power.id?.let { Line(R.string.unit_model, it) }
        power.paModuleType?.let { Line(R.string.unit_pa_type, it) }
        power.paModules?.let { Line(R.string.unit_pa_modules, it.toString()) }
        power.maxFmW?.let { Line(R.string.unit_max_fm, "$it W") }
        power.maxDabW?.let { Line(R.string.unit_max_dab, "$it W") }
        power.maxLevelDbm?.let { Line(R.string.unit_max_level, "$it dBm") }
        Text(stringResource(R.string.unit_revision, unit.revision, unit.version))
    }
}
