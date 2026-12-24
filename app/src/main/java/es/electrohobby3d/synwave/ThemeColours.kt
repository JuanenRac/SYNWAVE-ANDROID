// =============================================================================
// SYNWAVE - ThemeColours.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** The Material colours of a theme. */
fun Theme.colorScheme(): ColorScheme = (if (light) lightColorScheme() else darkColorScheme()).copy(
    primary = Color(accent),
    onPrimary = Color(onAccent),
    primaryContainer = Color(accent),
    onPrimaryContainer = Color(onAccent),
    secondary = Color(accent),
    onSecondary = Color(onAccent),
    secondaryContainer = Color(surface),
    onSecondaryContainer = Color(strong),
    tertiary = Color(accent),
    onTertiary = Color(onAccent),
    background = Color(bg),
    onBackground = Color(strong),
    surface = Color(bg),
    onSurface = Color(text),
    surfaceVariant = Color(surface),
    onSurfaceVariant = Color(muted),
    surfaceTint = Color(accent),
    surfaceContainerLowest = Color(bg),
    surfaceContainerLow = Color(surface),
    surfaceContainer = Color(surface),
    surfaceContainerHigh = Color(surface),
    surfaceContainerHighest = Color(surface),
    outline = Color(line),
    outlineVariant = Color(line),
    error = Color(alarm),
    onError = Color(bg),
    errorContainer = Color(alarmFill),
    onErrorContainer = Color(onAlarm),
    inverseSurface = Color(strong),
    inverseOnSurface = Color(bg),
    inversePrimary = Color(accent),
)
