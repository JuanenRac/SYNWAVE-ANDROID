// =============================================================================
// SYNWAVE - AppFeatures.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The sections of this application the person may switch off, each shown until then, and the changes this phone may
// order, each off until the person switches it on.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.KeyValueStore

/** [shipped] is how the switch stands before the person touches it; [changes] marks one that lets the phone change something. */
enum class Feature(val shipped: Boolean = true, val changes: Boolean = false) {
    METERS, LIVE_METERS, HISTORY, REPORT, CHECKS, NODES, OUTPUTS, FM_METERS, ANALYZER_FM, SYNC, NETWORK, NOTICES, CEILING, EWS, AIR_CHAIN, ANALYZER_CHECKS,
    CONTINUITY, RECORDER, ROLES, RDS2, MUX,
    MUX_CONTROL(shipped = false, changes = true),
    RECORDER_MARK(shipped = false, changes = true),
    BLACKBOX_KEEP(shipped = false, changes = true),
    STATION_NETWORK(shipped = false, changes = true),
    EXTERNAL_ENCODER(shipped = false, changes = true),
    CHAIN_NETWORK(shipped = false, changes = true),
    RDS_EDIT(shipped = false, changes = true),
    POWER_TIMETABLE(shipped = false, changes = true),
    RECEPTION_SWITCHES(shipped = false, changes = true),
    STATION_ENCODER(shipped = false, changes = true),
    STATION_LANGUAGE(shipped = false, changes = true),
    STATION_LEVELLER(shipped = false, changes = true),
    SERVER_CONFIG_EDIT(shipped = false, changes = true),
    PAIRING_SWITCHES(shipped = false, changes = true),
    CEILING_EDIT(shipped = false, changes = true),
    NOTICE_TEST(shipped = false, changes = true),
    EWS_END(shipped = false, changes = true),
    SYSTEM_PACKAGES(shipped = false, changes = true),
    RDS_TRAFFIC(shipped = false, changes = true),
    RDS_SOURCES(shipped = false, changes = true),
    STATION_OUTPUT(shipped = false, changes = true),
}

class AppFeatures(private val store: KeyValueStore) {
    fun on(feature: Feature): Boolean = store.get(key(feature))?.let { it != "0" } ?: feature.shipped

    fun set(feature: Feature, on: Boolean) = store.put(key(feature), if (on) "1" else "0")

    private fun key(feature: Feature) = "feature_" + feature.name.lowercase()
}
