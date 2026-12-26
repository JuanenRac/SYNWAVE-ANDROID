// =============================================================================
// SYNWAVE - Visuals.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The drawn parts the screens share: raised cards, icon discs, big buttons, state tiles, ring gauges, small charts and
// the path of the signal. Colours come from the theme, and every state is also told with an icon or words.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.Tone
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeviceHub
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Opens another page from a drawn part; does nothing where no pages are (the sign-in). */
internal val LocalNavigate = staticCompositionLocalOf<(Page) -> Unit> { {} }

/** Green, amber and red dark enough for a light page and bright enough for a dark one. */
@Composable
internal fun toneColour(tone: Tone): Color {
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    return when (tone) {
        Tone.GOOD -> if (light) Color(0xFF166534) else Color(0xFF34D17E)
        Tone.WARN -> if (light) Color(0xFF8A5300) else Color(0xFFFFB84D)
        Tone.BAD -> MaterialTheme.colorScheme.error
        Tone.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/** The icon that goes with a tone, so it is not told by colour alone. */
internal fun toneIcon(tone: Tone): ImageVector = when (tone) {
    Tone.GOOD -> Icons.Filled.CheckCircle
    Tone.WARN -> Icons.Filled.Warning
    Tone.BAD -> Icons.Filled.Error
    Tone.IDLE -> Icons.Filled.PauseCircle
}

/** The icon of each page, the same on the bar, on the buttons and on the titles. */
internal fun pageIcon(page: Page): ImageVector = when (page) {
    Page.STATUS -> Icons.Filled.Home
    Page.BROADCAST -> Icons.Filled.SettingsInputAntenna
    Page.STATIONS -> Icons.Filled.Radio
    Page.PROGRAMME -> Icons.AutoMirrored.Filled.List
    Page.ALARMS -> Icons.Filled.Notifications
    Page.MORE -> Icons.Filled.Menu
    Page.SPECTRUM -> Icons.Filled.GraphicEq
    Page.SERVER -> Icons.Filled.Dns
    Page.SETTINGS -> Icons.Filled.Settings
    Page.SYSTEM -> Icons.Filled.Memory
    Page.UPDATES -> Icons.Filled.SystemUpdate
    Page.BACKUP -> Icons.Filled.Backup
    Page.HELP -> Icons.AutoMirrored.Filled.Help
    Page.ABOUT -> Icons.Filled.Info
    Page.HISTORY -> Icons.Filled.History
    Page.CHECKS -> Icons.AutoMirrored.Filled.FactCheck
    Page.NODES -> Icons.Filled.Hub
    Page.APP -> Icons.Filled.PhoneAndroid
    Page.RDS -> Icons.Filled.Subtitles
    Page.POWER -> Icons.Filled.Bolt
    Page.RECEPTION -> Icons.Filled.CellTower
    Page.SERVER_CONFIG -> Icons.Filled.Tune
    Page.SYNC -> Icons.Filled.Sync
    Page.NETWORK -> Icons.Filled.Lan
    Page.NOTICES -> Icons.Filled.Campaign
    Page.CONTINUITY -> Icons.Filled.Restore
    Page.RECORDER -> Icons.Filled.FiberManualRecord
    Page.ROLES -> Icons.Filled.AdminPanelSettings
    Page.MUX -> Icons.Filled.DeviceHub
}

/** A card with a thin border and a faint wash of its tint. */
@Composable
internal fun Raised(modifier: Modifier = Modifier, tint: Color? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val wash = tint ?: MaterialTheme.colorScheme.primary
    val border = BorderStroke(1.dp, tint?.copy(alpha = 0.8f) ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    val body: @Composable () -> Unit = {
        Column(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(wash.copy(alpha = if (tint != null) 0.14f else 0.06f), Color.Transparent))),
            content = content,
        )
    }
    val colour = MaterialTheme.colorScheme.surfaceVariant
    val words = MaterialTheme.colorScheme.onSurface
    if (onClick == null) {
        Surface(modifier = modifier, shape = shape, color = colour, contentColor = words, border = border, content = body)
    } else {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = colour, contentColor = words, border = border, content = body)
    }
}

/** An icon in a soft coloured disc. The words beside it say what it is, so it is not read out. */
@Composable
internal fun IconBadge(icon: ImageVector, tint: Color = MaterialTheme.colorScheme.primary, size: Dp = 44.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(tint.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.56f))
    }
}

/** A small card with one state: icon, what it is and what it says. */
@Composable
internal fun StateTile(icon: ImageVector, label: String, value: String, tone: Tone, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val colour = toneColour(tone)
    Raised(modifier.semantics(mergeDescendants = true) { }, tint = colour.takeIf { tone != Tone.IDLE }, onClick = onClick) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconBadge(icon, colour, 36.dp)
                Icon(toneIcon(tone), contentDescription = null, tint = colour, modifier = Modifier.size(18.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

/** A big button with its icon above its words. */
@Composable
internal fun MenuTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Raised(modifier.heightIn(min = 108.dp), onClick = onClick) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconBadge(icon, size = 52.dp)
            Text(label, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        }
    }
}

/** Two to a row; a lone last one keeps its half. */
@Composable
internal fun <T> Pairs(items: List<T>, content: @Composable (T, Modifier) -> Unit) {
    items.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { content(it, Modifier.weight(1f)) }
            if (row.size == 1) Box(Modifier.weight(1f))
        }
    }
}

/** A three quarter ring filled to [fraction]; empty without a reading. */
@Composable
internal fun RingGauge(fraction: Float?, centre: String, caption: String, tone: Tone, modifier: Modifier = Modifier) {
    val colour = if (tone == Tone.IDLE) MaterialTheme.colorScheme.primary else toneColour(tone)
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val shown by animateFloatAsState(fraction ?: 0f, tween(500), label = "gauge")
    Column(modifier.semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(112.dp)) {
                val width = 10.dp.toPx()
                val arc = Size(size.width - width, size.height - width)
                val at = Offset(width / 2, width / 2)
                drawArc(track, 135f, 270f, false, at, arc, style = Stroke(width, cap = StrokeCap.Round))
                if (fraction != null) drawArc(colour, 135f, 270f * shown, false, at, arc, style = Stroke(width, cap = StrokeCap.Round))
            }
            Text(centre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(86.dp))
        }
        Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** A bar filled to [fraction]; the figure is written beside it by the caller. */
@Composable
internal fun FillBar(fraction: Float?, tone: Tone = Tone.IDLE) {
    val colour = if (tone == Tone.IDLE) MaterialTheme.colorScheme.primary else toneColour(tone)
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val shown by animateFloatAsState(fraction ?: 0f, tween(500), label = "bar")
    Canvas(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).clearAndSetSemantics { }) {
        drawRect(track)
        drawRect(colour, size = Size(size.width * shown, size.height))
    }
}

/** A small line of the values seen; a gap where there was none. Flat in the middle when nothing changed. */
@Composable
internal fun Sparkline(values: List<Double?>, description: String) {
    val known = values.filterNotNull()
    if (known.size < 2) return
    val low = known.min()
    val span = known.max() - low
    val colour = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(28.dp).semantics { contentDescription = description }) {
        val step = size.width / (values.size - 1)
        val path = Path()
        var drawing = false
        values.forEachIndexed { index, value ->
            if (value == null) {
                drawing = false
            } else {
                val part = if (span > 0.0) ((value - low) / span).toFloat() else 0.5f
                val y = size.height - 2.dp.toPx() - part * (size.height - 4.dp.toPx())
                if (drawing) path.lineTo(index * step, y) else path.moveTo(index * step, y)
                drawing = true
            }
        }
        drawPath(path, colour, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** One block of the path of the signal. [details] are shown when it is touched; [live] makes the link after it move. */
internal class PathBlock(
    val icon: ImageVector,
    val title: String,
    val state: String,
    val tone: Tone,
    val details: List<String> = emptyList(),
    val live: Boolean = false,
    val page: Page? = null,
)

/** The blocks of a signal from top to bottom, joined by links; touching one opens its detail. */
@Composable
internal fun SignalPath(blocks: List<PathBlock>) {
    var open by remember { mutableStateOf<Int?>(null) }
    val navigate = LocalNavigate.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.vis_tap_detail), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        blocks.forEachIndexed { index, block ->
            val colour = toneColour(block.tone)
            Raised(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, tint = colour.takeIf { block.tone != Tone.IDLE }, onClick = { open = index }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconBadge(block.icon, colour)
                    Column(Modifier.weight(1f)) {
                        Text(block.title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(block.state, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Icon(toneIcon(block.tone), contentDescription = null, tint = colour, modifier = Modifier.size(20.dp))
                }
            }
            if (index < blocks.lastIndex) Link(block.live)
        }
    }
    val chosen = open?.let(blocks::getOrNull) ?: return
    AlertDialog(
        onDismissRequest = { open = null },
        icon = { IconBadge(chosen.icon, toneColour(chosen.tone)) },
        title = { Text(chosen.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(chosen.state, fontWeight = FontWeight.Bold)
                chosen.details.forEach { Text(it) }
            }
        },
        confirmButton = { TextButton(onClick = { open = null }) { Text(stringResource(R.string.close)) } },
        dismissButton = chosen.page?.let { page ->
            {
                TextButton(onClick = {
                    open = null
                    navigate(page)
                }) { Text(stringResource(pageTitle(page))) }
            }
        },
    )
}

/** A short link between two blocks, with dots that travel down it while something flows. */
@Composable
private fun Link(live: Boolean) {
    val colour = if (live) toneColour(Tone.GOOD) else MaterialTheme.colorScheme.outlineVariant
    val moving = if (live) rememberInfiniteTransition(label = "link") else null
    val phase = moving?.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "dots")
    Canvas(Modifier.width(12.dp).height(26.dp).clearAndSetSemantics { }) {
        drawLine(colour, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2.dp.toPx())
        if (phase != null) {
            for (dot in 0 until 2) {
                val at = (phase.value + dot * 0.5f) % 1f
                drawCircle(colour, 4.dp.toPx(), Offset(size.width / 2, size.height * at))
            }
        }
    }
}
