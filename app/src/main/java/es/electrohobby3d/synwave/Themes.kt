// =============================================================================
// SYNWAVE - Themes.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The themes, the same catalogue as SYNWAVE-STUDIO (test resource themes.json). The main one is the white, silver, red
// and black of the logo and banner. A theme changes colours only: every state is also told in words.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*

/** The colours of one theme, as 0xAARRGGBB. */
data class Theme(
    val id: String,
    val label: Int,
    val light: Boolean,
    val bg: Long,
    val surface: Long,
    val line: Long,
    val muted: Long,
    val text: Long,
    val strong: Long,
    val accent: Long,
    val onAccent: Long,
    val alarm: Long,
    val alarmFill: Long,
    val onAlarm: Long,
)

/** The choice that follows the light or dark setting of the system. */
const val THEME_AUTO = "auto"

const val DEFAULT_THEME = "synwave"

val THEMES: List<Theme> = listOf(
    Theme("synwave", R.string.theme_synwave, light = false,
        bg = 0xFF0B0B0D, surface = 0xFF16171A, line = 0xFF5E656E, muted = 0xFF9BA1A8, text = 0xFFD8DDE4, strong = 0xFFFFFFFF, accent = 0xFFD90429, onAccent = 0xFFFFFFFF, alarm = 0xFFFF2A3C, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("synwave-light", R.string.theme_synwave_light, light = true,
        bg = 0xFFFFFFFF, surface = 0xFFF1F3F5, line = 0xFF767D86, muted = 0xFF565C64, text = 0xFF2B2E33, strong = 0xFF0B0B0D, accent = 0xFFD90429, onAccent = 0xFFFFFFFF, alarm = 0xFFB00020, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("silver", R.string.theme_silver, light = false,
        bg = 0xFF17191D, surface = 0xFF22252A, line = 0xFF767E88, muted = 0xFFB4BAC2, text = 0xFFDDE1E6, strong = 0xFFFFFFFF, accent = 0xFFD8DDE4, onAccent = 0xFF0B0B0D, alarm = 0xFFFF6B76, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("silver-light", R.string.theme_silver_light, light = true,
        bg = 0xFFE9ECEF, surface = 0xFFDDE1E5, line = 0xFF666D76, muted = 0xFF454B53, text = 0xFF23262B, strong = 0xFF000000, accent = 0xFF4A5059, onAccent = 0xFFFFFFFF, alarm = 0xFF98001B, alarmFill = 0xFFC0001F, onAlarm = 0xFFFFFFFF),
    Theme("crimson", R.string.theme_crimson, light = false,
        bg = 0xFF16060A, surface = 0xFF240A11, line = 0xFF9A5A66, muted = 0xFFD0A3AC, text = 0xFFF0DDE0, strong = 0xFFFFFFFF, accent = 0xFFFF4D5E, onAccent = 0xFF16060A, alarm = 0xFFFF6B76, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("crimson-light", R.string.theme_crimson_light, light = true,
        bg = 0xFFFFF7F8, surface = 0xFFFDEAEC, line = 0xFF9B6B72, muted = 0xFF6E474E, text = 0xFF3D2227, strong = 0xFF1C0A0D, accent = 0xFFA3001F, onAccent = 0xFFFFFFFF, alarm = 0xFFA8001C, alarmFill = 0xFFC4001F, onAlarm = 0xFFFFFFFF),
    Theme("midnight", R.string.theme_midnight, light = false,
        bg = 0xFF050A1A, surface = 0xFF0D1530, line = 0xFF4F66A8, muted = 0xFF98A8DC, text = 0xFFDBE2FF, strong = 0xFFFFFFFF, accent = 0xFF8DA2FF, onAccent = 0xFF050A1A, alarm = 0xFFFF6B76, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("daylight", R.string.theme_daylight, light = true,
        bg = 0xFFF8FAFD, surface = 0xFFEAF0F8, line = 0xFF6B7D99, muted = 0xFF4C5B73, text = 0xFF1F2A3D, strong = 0xFF0A1220, accent = 0xFF1D4ED8, onAccent = 0xFFFFFFFF, alarm = 0xFFB00020, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("ocean", R.string.theme_ocean, light = false,
        bg = 0xFF04161B, surface = 0xFF09262E, line = 0xFF2F8290, muted = 0xFF8FCBD4, text = 0xFFDCF8FC, strong = 0xFFFFFFFF, accent = 0xFF4FE3F5, onAccent = 0xFF04161B, alarm = 0xFFFF7A83, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("ocean-light", R.string.theme_ocean_light, light = true,
        bg = 0xFFF3FBFC, surface = 0xFFE2F3F5, line = 0xFF4F858C, muted = 0xFF30636A, text = 0xFF14363B, strong = 0xFF041A1D, accent = 0xFF00687A, onAccent = 0xFFFFFFFF, alarm = 0xFFB00020, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("forest", R.string.theme_forest, light = false,
        bg = 0xFF06140C, surface = 0xFF0D2416, line = 0xFF3A8558, muted = 0xFF94C9A8, text = 0xFFE2F8EA, strong = 0xFFFFFFFF, accent = 0xFF6FE89B, onAccent = 0xFF06140C, alarm = 0xFFFF6B76, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("meadow", R.string.theme_meadow, light = true,
        bg = 0xFFF6FBF6, surface = 0xFFE7F3E8, line = 0xFF5E8464, muted = 0xFF3F6146, text = 0xFF1D3322, strong = 0xFF08170C, accent = 0xFF1C6B34, onAccent = 0xFFFFFFFF, alarm = 0xFFB00020, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("amber", R.string.theme_amber, light = false,
        bg = 0xFF140D02, surface = 0xFF231806, line = 0xFF8A7030, muted = 0xFFD0B677, text = 0xFFF7EAD0, strong = 0xFFFFFFFF, accent = 0xFFFFC247, onAccent = 0xFF140D02, alarm = 0xFFFF6B76, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("sand", R.string.theme_sand, light = true,
        bg = 0xFFFBF7EE, surface = 0xFFF2EAD8, line = 0xFF8A7650, muted = 0xFF665532, text = 0xFF382E1A, strong = 0xFF171105, accent = 0xFF85560A, onAccent = 0xFFFFFFFF, alarm = 0xFFA8001C, alarmFill = 0xFFC4001F, onAlarm = 0xFFFFFFFF),
    Theme("violet", R.string.theme_violet, light = false,
        bg = 0xFF120A22, surface = 0xFF1F1239, line = 0xFF7A5FC0, muted = 0xFFBDA9EA, text = 0xFFEFE6FF, strong = 0xFFFFFFFF, accent = 0xFFC9A0FF, onAccent = 0xFF120A22, alarm = 0xFFFF6B76, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("lavender", R.string.theme_lavender, light = true,
        bg = 0xFFFAF8FF, surface = 0xFFEFEAFC, line = 0xFF7B6CA6, muted = 0xFF574A80, text = 0xFF2E2549, strong = 0xFF130C26, accent = 0xFF6432B8, onAccent = 0xFFFFFFFF, alarm = 0xFFB00020, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("terminal", R.string.theme_terminal, light = false,
        bg = 0xFF010A04, surface = 0xFF05180C, line = 0xFF238A47, muted = 0xFF62C786, text = 0xFFB9FFD0, strong = 0xFFE8FFF0, accent = 0xFF38FF86, onAccent = 0xFF010A04, alarm = 0xFFFF6B76, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("mono", R.string.theme_mono, light = false,
        bg = 0xFF101010, surface = 0xFF1C1C1C, line = 0xFF707070, muted = 0xFFA8A8A8, text = 0xFFE0E0E0, strong = 0xFFFFFFFF, accent = 0xFFEEEEEE, onAccent = 0xFF101010, alarm = 0xFFFF6B76, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("contrast-dark", R.string.theme_contrast_dark, light = false,
        bg = 0xFF000000, surface = 0xFF0D0D0D, line = 0xFFC8C8C8, muted = 0xFFE0E0E0, text = 0xFFF2F2F2, strong = 0xFFFFFFFF, accent = 0xFFFFFF00, onAccent = 0xFF000000, alarm = 0xFFFF8A8A, alarmFill = 0xFFD90429, onAlarm = 0xFFFFFFFF),
    Theme("contrast-light", R.string.theme_contrast_light, light = true,
        bg = 0xFFFFFFFF, surface = 0xFFF2F2F2, line = 0xFF333333, muted = 0xFF222222, text = 0xFF111111, strong = 0xFF000000, accent = 0xFF0000A0, onAccent = 0xFFFFFFFF, alarm = 0xFF8B0000, alarmFill = 0xFFB00000, onAlarm = 0xFFFFFFFF),
)

/** A stored value that is not a theme of the catalogue falls back to the main one. */
fun themeChoice(stored: String?): String =
    if (stored == THEME_AUTO || THEMES.any { it.id == stored }) stored!! else DEFAULT_THEME

/** The theme to draw for a choice. */
fun resolveTheme(choice: String, systemDark: Boolean): Theme {
    val id = if (choice != THEME_AUTO) themeChoice(choice) else if (systemDark) DEFAULT_THEME else "$DEFAULT_THEME-light"
    return THEMES.first { it.id == id }
}
