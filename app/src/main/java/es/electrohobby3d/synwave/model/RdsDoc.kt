// =============================================================================
// SYNWAVE - RdsDoc.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The RDS settings of the server as the phone edits them. The server holds every rule; what is checked here only spares a
// person an order that would be refused. No program takes these settings to the transmitter.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.network.Command
import org.json.JSONArray
import org.json.JSONObject

/**
 * How much of the editor is shown (preference `rds_profile` of the server). It grants nothing. RDS2 shows what complete
 * shows and the plan of the additional carriers; the other four leave those out.
 */
enum class RdsProfile { BASIC, INTERMEDIATE, ADVANCED, COMPLETE, RDS2;
    val key: String get() = name.lowercase()
    fun shows(needed: RdsProfile): Boolean = ordinal >= needed.ordinal
}

fun rdsProfileOf(data: JSONObject): RdsProfile? =
    data.optJSONObject("preferences")?.optString("rds_profile")?.let { name -> RdsProfile.entries.firstOrNull { it.key == name } }

fun rdsProfileCommand(profile: RdsProfile) =
    Command("/api/v1/preferences", "preferences.write", "preferences", JSONObject().put("changes", JSONObject().put("rds_profile", profile.key)))

/** [settings] is the whole document, kept as it came so that what the phone does not edit goes back untouched. */
data class RdsDoc(val revision: Long, val settings: JSONObject, val onPs: String, val onRt: String, val encoderConnected: Boolean, val rds2: Rds2? = null)

fun rdsDocOf(data: JSONObject): RdsDoc? {
    val settings = data.optJSONObject("settings") ?: return null
    val on = data.optJSONObject("effective")
    return RdsDoc(
        data.optLong("revision", -1), settings, on?.optString("ps").orEmpty(), on?.optString("radiotext").orEmpty(),
        data.optBoolean("encoder_connected"), rds2Of(data),
    )
}

fun rdsCommand(baseRevision: Long, settings: JSONObject) =
    Command("/api/v1/rds/settings", "rds.settings", "rds", JSONObject().put("base_revision", baseRevision).put("settings", settings))

/** The frequencies of a text such as "98.1, 104.5": null when one is not from 87.6 to 107.9 MHz in steps of 0.1. */
fun frequenciesOf(text: String): List<Double>? {
    val parts = text.split(',', ';', ' ').map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.size > 25) return null
    return parts.map { part ->
        val mhz = part.toDoubleOrNull() ?: return null
        val tenths = Math.round(mhz * 10)
        if (tenths < 876 || tenths > 1079 || Math.abs(mhz * 10 - tenths) > 1e-6) return null
        tenths / 10.0
    }
}

fun frequencyText(settings: JSONObject): String {
    val list: JSONArray = settings.optJSONArray("af") ?: return ""
    return (0 until list.length()).joinToString(", ") { list.optDouble(it).toString() }
}

/** The first field that the server would refuse, or null. */
fun rdsProblem(settings: JSONObject): String? {
    val pi = settings.optString("pi")
    if (pi.isNotEmpty() && !Regex("[0-9A-Fa-f]{4}").matches(pi)) return "pi"
    if (settings.optBoolean("enabled") && pi.isEmpty()) return "pi"
    if (settings.optString("ps").length > 8) return "ps"
    if (settings.optString("radiotext").length > 64) return "radiotext"
    if (settings.optInt("pty", -1) !in 0..31) return "pty"
    return null
}
