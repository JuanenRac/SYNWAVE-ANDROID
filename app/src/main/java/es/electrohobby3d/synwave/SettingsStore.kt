// =============================================================================
// SYNWAVE - SettingsStore.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import android.content.Context

/** The settings on the device. They hold no secret and are not copied to backups. */
class SettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences("server", Context.MODE_PRIVATE)

    /** The saved servers; the single one of an earlier version becomes the first. */
    fun loadBook(): ProfileBook = preferences.getString("book", null)?.let(ProfileBook::decode)
        ?: ProfileBook(
            listOf(
                Profile("", listOf("ethernet", "screen_wifi", "fingerprint", "path").associateWith { preferences.getString(it, "").orEmpty() }),
            ),
        )

    fun saveBook(book: ProfileBook) {
        preferences.edit().putString("book", book.encode()).remove("ethernet").remove("screen_wifi").remove("fingerprint").remove("path").apply()
    }

    /** The chosen theme; the main one when nothing or something unknown is stored. */
    fun loadTheme(): String = themeChoice(preferences.getString("theme", null))

    fun saveTheme(choice: String) {
        preferences.edit().putString("theme", choice).apply()
    }
}

fun settingsOf(profile: Profile): ServerSettings = ServerSettings(
    ethernetAddress = profile.values["ethernet"].orEmpty(),
    screenWifiAddress = profile.values["screen_wifi"].orEmpty(),
    fingerprint = profile.values["fingerprint"].orEmpty(),
    choice = PathChoice.entries.firstOrNull { it.name == profile.values["path"] } ?: PathChoice.AUTO,
)

fun profileOf(name: String, settings: ServerSettings): Profile = Profile(
    name,
    mapOf("ethernet" to settings.ethernetAddress, "screen_wifi" to settings.screenWifiAddress, "fingerprint" to settings.fingerprint, "path" to settings.choice.name),
)
