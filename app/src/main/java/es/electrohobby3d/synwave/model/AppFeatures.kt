// =============================================================================
// SYNWAVE - AppFeatures.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The sections of this application the person may switch off. Each is shown until it is switched off.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.KeyValueStore

enum class Feature { METERS, HISTORY, REPORT, CHECKS, NODES }

class AppFeatures(private val store: KeyValueStore) {
    fun on(feature: Feature): Boolean = store.get(key(feature)) != "0"

    fun set(feature: Feature, on: Boolean) = store.put(key(feature), if (on) "1" else "0")

    private fun key(feature: Feature) = "feature_" + feature.name.lowercase()
}
