// =============================================================================
// SYNWAVE - AppPage.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The page with the lock of the phone and the switches of the sections of the application.
package es.electrohobby3d.synwave

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import es.electrohobby3d.synwave.model.AppFeatures
import es.electrohobby3d.synwave.model.Feature

/** The switches of the sections; null in a preview, where everything is shown. */
val LocalFeatures = compositionLocalOf<AppFeatures?> { null }

@Composable
internal fun featureOn(feature: Feature): Boolean = LocalFeatures.current?.on(feature) != false

private fun featureName(feature: Feature): Int = when (feature) {
    Feature.METERS -> R.string.feature_meters
    Feature.CONTINUITY -> R.string.page_continuity
    Feature.RECORDER -> R.string.page_recorder
    Feature.ROLES -> R.string.page_roles
    Feature.RDS2 -> R.string.rds2_title
    Feature.MUX -> R.string.page_mux
    Feature.MUX_CONTROL -> R.string.feature_mux_control
    Feature.RECORDER_MARK -> R.string.feature_recorder_mark
    Feature.BLACKBOX_KEEP -> R.string.feature_blackbox_keep
    Feature.LIVE_METERS -> R.string.feature_live_meters
    Feature.RDS_EDIT -> R.string.feature_rds_edit
    Feature.POWER_TIMETABLE -> R.string.feature_power
    Feature.RECEPTION_SWITCHES -> R.string.feature_reception
    Feature.OUTPUTS -> R.string.feature_outputs
    Feature.HISTORY -> R.string.feature_history
    Feature.REPORT -> R.string.feature_report
    Feature.CHECKS -> R.string.feature_checks
    Feature.NODES -> R.string.feature_nodes
    Feature.FM_METERS -> R.string.feature_fm_meters
    Feature.ANALYZER_FM -> R.string.feature_analyzer_fm
    Feature.SYNC -> R.string.page_sync
    Feature.NETWORK -> R.string.page_network
    Feature.NOTICES -> R.string.page_notices
    Feature.EWS -> R.string.ews_title
    Feature.AIR_CHAIN -> R.string.chain_title
    Feature.ANALYZER_CHECKS -> R.string.checks_rf_title
    Feature.RDS_TRAFFIC -> R.string.feature_rds_traffic
    Feature.RDS_SOURCES -> R.string.feature_rds_sources
    Feature.STATION_OUTPUT -> R.string.feature_station_output
    Feature.EWS_END -> R.string.feature_ews_end
    Feature.SYSTEM_PACKAGES -> R.string.feature_system_packages
    Feature.CEILING -> R.string.ceiling_title
    Feature.STATION_ENCODER -> R.string.feature_station_encoder
    Feature.STATION_LANGUAGE -> R.string.feature_station_language
    Feature.STATION_LEVELLER -> R.string.feature_station_leveller
    Feature.SERVER_CONFIG_EDIT -> R.string.feature_server_config
    Feature.PAIRING_SWITCHES -> R.string.feature_pairing
    Feature.CEILING_EDIT -> R.string.feature_ceiling_edit
    Feature.NOTICE_TEST -> R.string.feature_notice_test
    Feature.STATION_NETWORK -> R.string.feature_station_network
    Feature.EXTERNAL_ENCODER -> R.string.feature_external_encoder
    Feature.CHAIN_NETWORK -> R.string.feature_chain_network
}

@Composable
fun AppPage() {
    LocalLockGate.current?.let { LockCard(it) }
    val features = LocalFeatures.current ?: return
    var version by remember { mutableIntStateOf(0) }
    listOf(
        false to (R.string.sections_title to R.string.sections_note),
        true to (R.string.changes_title to R.string.changes_note),
    ).forEach { (changes, words) ->
        SettingsCard(stringResource(words.first)) {
            Text(stringResource(words.second), style = MaterialTheme.typography.bodySmall)
            Feature.entries.filter { it.changes == changes }.forEach { feature ->
                val on = remember(version) { features.on(feature) }
                SwitchRow(stringResource(featureName(feature)), "", on, true) {
                    features.set(feature, it)
                    version++
                }
            }
        }
    }
}
