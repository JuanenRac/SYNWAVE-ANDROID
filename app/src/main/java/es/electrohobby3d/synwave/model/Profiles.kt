// =============================================================================
// SYNWAVE - Profiles.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The servers saved on this phone.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** A named server. [values] are its connection settings; no secret is among them. */
data class Profile(val name: String, val values: Map<String, String> = emptyMap())

const val PROFILES_MAX = 8
const val PROFILE_NAME_MAX = 40

/** The servers saved on this phone and the one in use. There is always at least one. */
data class ProfileBook(val profiles: List<Profile> = listOf(Profile("")), val active: Int = 0) {
    val current: Profile get() = profiles[active]

    fun select(index: Int): ProfileBook = if (index in profiles.indices) copy(active = index) else this

    fun update(profile: Profile): ProfileBook =
        copy(profiles = profiles.mapIndexed { index, old -> if (index == active) profile.copy(name = profile.name.trim().take(PROFILE_NAME_MAX)) else old })

    /** A new empty one, in use at once. */
    fun add(): ProfileBook = if (profiles.size >= PROFILES_MAX) this else ProfileBook(profiles + Profile(""), profiles.size)

    /** Removes the one in use; the last one is only emptied. */
    fun remove(): ProfileBook {
        val left = profiles.filterIndexed { index, _ -> index != active }
        return if (left.isEmpty()) ProfileBook() else ProfileBook(left, (active - 1).coerceAtLeast(0))
    }

    fun encode(): String {
        val list = JSONArray()
        profiles.forEach { profile ->
            val values = JSONObject()
            profile.values.forEach { (key, value) -> values.put(key, value) }
            list.put(JSONObject().put("name", profile.name).put("values", values))
        }
        return JSONObject().put("active", active).put("profiles", list).toString()
    }

    companion object {
        /** Null when the text is not a saved book. */
        fun decode(text: String): ProfileBook? = try {
            val json = JSONObject(text)
            val list = json.getJSONArray("profiles")
            val profiles = (0 until minOf(list.length(), PROFILES_MAX)).map { index ->
                val entry = list.getJSONObject(index)
                val values = entry.getJSONObject("values")
                Profile(entry.getString("name"), values.keys().asSequence().associateWith { values.getString(it) })
            }
            if (profiles.isEmpty()) null else ProfileBook(profiles, json.optInt("active").coerceIn(0, profiles.size - 1))
        } catch (_: JSONException) {
            null
        }
    }
}
