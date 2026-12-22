// =============================================================================
// SYNWAVE - SettingsStore.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import android.content.Context

/** The settings on the device. They hold no secret and are not copied to backups. */
class SettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences("server", Context.MODE_PRIVATE)

    fun load(): ServerSettings = ServerSettings(
        ethernetAddress = preferences.getString("ethernet", "").orEmpty(),
        screenWifiAddress = preferences.getString("screen_wifi", "").orEmpty(),
        fingerprint = preferences.getString("fingerprint", "").orEmpty(),
        choice = PathChoice.entries.firstOrNull { it.name == preferences.getString("path", null) } ?: PathChoice.AUTO,
    )

    /** The chosen theme; the main one when nothing or something unknown is stored. */
    fun loadTheme(): String = themeChoice(preferences.getString("theme", null))

    fun saveTheme(choice: String) {
        preferences.edit().putString("theme", choice).apply()
    }

    fun save(settings: ServerSettings) {
        preferences.edit()
            .putString("ethernet", settings.ethernetAddress)
            .putString("screen_wifi", settings.screenWifiAddress)
            .putString("fingerprint", settings.fingerprint)
            .putString("path", settings.choice.name)
            .apply()
    }
}
