// =============================================================================
// SYNWAVE - UnitProfile.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// What the factory fixed the unit for (GET /api/v1/equipment): FM, DAB or both, and its power model. It hides pages and
// blocks and removes nothing. Without a profile that is understood everything is shown: the server is the one that
// refuses what the unit may not do.
package es.electrohobby3d.synwave.model

import org.json.JSONObject

data class PowerModel(
    val id: String?,
    val paModuleType: String?,
    val paModules: Int?,
    val maxFmW: Double?,
    val maxDabW: Double?,
    val maxLevelDbm: Double?,
)

/** [source] is default, factory or unreadable; only a profile that can be read hides anything. */
data class UnitProfile(
    val version: String,
    val source: String,
    val revision: Int,
    val purpose: String?,
    val dacModule: String?,
    val power: PowerModel,
    val features: Map<String, Boolean>,
) {
    fun has(feature: String): Boolean = source == "unreadable" || features[feature] != false
}

private fun JSONObject.text(name: String): String? = if (isNull(name) || !has(name)) null else optString(name)

private fun JSONObject.figure(name: String): Double? = if (isNull(name) || !has(name)) null else optDouble(name).takeIf { it.isFinite() }

fun unitProfileOf(data: JSONObject): UnitProfile? {
    val features = data.optJSONObject("features") ?: return null
    val power = data.optJSONObject("power_model") ?: JSONObject()
    return UnitProfile(
        data.text("profile_version").orEmpty(), data.text("source") ?: "default", data.optInt("revision"), data.text("purpose"),
        data.text("dac_module"),
        PowerModel(
            power.text("id"), power.text("pa_module_type"), power.figure("pa_modules")?.toInt(), power.figure("max_fm_w"),
            power.figure("max_dab_w"), power.figure("max_level_dbm"),
        ),
        features.keys().asSequence().associateWith { features.optBoolean(it, true) },
    )
}

/** Whether [profile] leaves [feature] to be shown; a null feature and a null profile are always shown. */
fun shows(profile: UnitProfile?, feature: String?): Boolean = feature == null || profile == null || profile.has(feature)
