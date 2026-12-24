// =============================================================================
// SYNWAVE - ThemesTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import kotlin.math.pow
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private fun luminance(colour: Long): Double {
    val (r, g, b) = listOf(16, 8, 0).map { shift ->
        val unit = ((colour shr shift) and 0xFF) / 255.0
        if (unit <= 0.04045) unit / 12.92 else ((unit + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

private fun contrast(a: Long, b: Long): Double {
    val x = luminance(a)
    val y = luminance(b)
    return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
}

private fun tokens(theme: Theme): Map<String, Long> = mapOf(
    "bg" to theme.bg, "surface" to theme.surface, "line" to theme.line, "muted" to theme.muted, "text" to theme.text,
    "strong" to theme.strong, "accent" to theme.accent, "on-accent" to theme.onAccent, "alarm" to theme.alarm,
    "alarm-fill" to theme.alarmFill, "on-alarm" to theme.onAlarm,
)

class ThemesTest {
    /** The same file as src/themes.json of SYNWAVE-STUDIO. */
    private val catalogue = JSONObject(javaClass.classLoader!!.getResource("themes.json")!!.readText())

    @Test
    fun theThemesAreTheOnesOfStudio() {
        val listed = catalogue.getJSONArray("themes")
        assertEquals(listed.length(), THEMES.size)
        THEMES.forEachIndexed { index, theme ->
            val entry = listed.getJSONObject(index)
            assertEquals(entry.getString("id"), theme.id)
            val colours = entry.getJSONObject("tokens")
            assertEquals(theme.id, colours.length(), tokens(theme).size)
            for ((name, value) in tokens(theme)) {
                assertEquals("${theme.id} $name", colours.getString(name).drop(1).toLong(16) or 0xFF000000, value)
            }
        }
        assertEquals(catalogue.getString("default"), DEFAULT_THEME)
    }

    @Test
    fun theMainThemeIsBlackSilverWhiteAndRed() {
        val main = resolveTheme(DEFAULT_THEME, true)
        assertEquals(0xFF0B0B0D, main.bg)
        assertEquals(0xFFD8DDE4, main.text)
        assertEquals(0xFFFFFFFF, main.strong)
        assertEquals(0xFFD90429, main.accent)
    }

    @Test
    fun everyThemeHasEnoughContrast() {
        for (theme in THEMES) {
            for (ground in listOf(theme.bg, theme.surface)) {
                for (ink in listOf(theme.strong, theme.text, theme.muted, theme.alarm)) {
                    assertTrue("${theme.id} text", contrast(ink, ground) >= 4.5)
                }
                assertTrue("${theme.id} line", contrast(theme.line, ground) >= 3.0)
                assertTrue("${theme.id} accent", contrast(theme.accent, ground) >= 3.0)
            }
            assertTrue("${theme.id} on accent", contrast(theme.onAccent, theme.accent) >= 4.5)
            assertTrue("${theme.id} on alarm", contrast(theme.onAlarm, theme.alarmFill) >= 4.5)
            assertEquals(theme.id, luminance(theme.bg) > 0.5, theme.light)
        }
    }

    @Test
    fun anUnknownChoiceIsTheMainTheme() {
        assertEquals(DEFAULT_THEME, themeChoice(null))
        assertEquals(DEFAULT_THEME, themeChoice("no-such-theme"))
        assertEquals("ocean", themeChoice("ocean"))
        assertEquals(THEME_AUTO, themeChoice(THEME_AUTO))
    }

    @Test
    fun followingTheSystemPicksTheLightOrTheDarkMainTheme() {
        assertEquals("synwave", resolveTheme(THEME_AUTO, true).id)
        assertEquals("synwave-light", resolveTheme(THEME_AUTO, false).id)
        assertEquals("ocean", resolveTheme("ocean", false).id)
    }
}
