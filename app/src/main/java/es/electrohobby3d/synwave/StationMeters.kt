// =============================================================================
// SYNWAVE - StationMeters.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Level meters as in a studio: a dBFS scale, green, amber and red zones, the RMS level as a bar and the peak held as a mark.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import java.util.Locale
import androidx.compose.foundation.shape.RoundedCornerShape

private val GREEN = Color(0xFF22A85A)
private val AMBER = Color(0xFFE0A100)
private val RED = Color(0xFFE0313F)

/** One channel: its name and numbers, and the bar under them. [at] is the time of the reading, so the held peak can fall. */
@Composable
private fun Meter(name: String, peak: Double?, rms: Double?, at: Long) {
    fun number(value: Double?) = value?.let { String.format(Locale.getDefault(), "%.0f", it) }
    val none = stringResource(R.string.stations_no_level)
    val words = if (peak == null && rms == null) none else stringResource(R.string.stations_level, number(peak) ?: "—", number(rms) ?: "—")
    val holder = remember { PeakHold() }
    val held = remember(peak, at) { holder.next(peak, at) }
    val fill by animateFloatAsState(meterFill(rms), tween(400), label = "rms")
    val mark by animateFloatAsState(meterFill(held), tween(250), label = "peak")
    val tick = MaterialTheme.colorScheme.onSurface
    Text("$name · $words", style = MaterialTheme.typography.bodySmall)
    // The line above says the same, so the bar is not read out.
    Canvas(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(3.dp)).clearAndSetSemantics { }) {
        val edges = listOf(0f, meterFill(METER_AMBER_DB), meterFill(METER_RED_DB), 1f)
        listOf(GREEN, AMBER, RED).forEachIndexed { index, colour ->
            val from = edges[index]
            val to = edges[index + 1]
            drawRect(colour.copy(alpha = 0.22f), Offset(size.width * from, 0f), Size(size.width * (to - from), size.height))
            val lit = minOf(fill, to)
            if (lit > from) drawRect(colour, Offset(size.width * from, 0f), Size(size.width * (lit - from), size.height))
        }
        if (held != null) {
            val width = 3.dp.toPx()
            drawRect(tick, Offset((size.width * mark - width / 2).coerceIn(0f, size.width - width), 0f), Size(width, size.height))
        }
    }
}

/** One level in dBFS as a studio bar with the same zones; nothing drawn when the server gave none. */
@Composable
internal fun LevelMeter(name: String, db: Double?) {
    val fill by animateFloatAsState(meterFill(db), tween(400), label = "level")
    val words = db?.let { String.format(Locale.getDefault(), "%.0f dBFS", it) } ?: stringResource(R.string.stations_no_level)
    Text("$name · $words", style = MaterialTheme.typography.bodySmall)
    Canvas(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(3.dp)).clearAndSetSemantics { }) {
        val edges = listOf(0f, meterFill(METER_AMBER_DB), meterFill(METER_RED_DB), 1f)
        listOf(GREEN, AMBER, RED).forEachIndexed { index, colour ->
            val from = edges[index]
            val to = edges[index + 1]
            drawRect(colour.copy(alpha = 0.22f), Offset(size.width * from, 0f), Size(size.width * (to - from), size.height))
            val lit = minOf(fill, to)
            if (lit > from) drawRect(colour, Offset(size.width * from, 0f), Size(size.width * (lit - from), size.height))
        }
    }
}

/** The dBFS numbers under a pair of meters. */
@Composable
private fun Scale() {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    Canvas(Modifier.fillMaxWidth().height(16.dp).clearAndSetSemantics { }) {
        METER_MARKS.forEach { mark ->
            val text = measurer.measure(mark.toString(), style)
            val x = size.width * meterFill(mark.toDouble()) - text.size.width / 2f
            drawText(text, topLeft = Offset(x.coerceIn(0f, size.width - text.size.width), 0f))
        }
    }
}

/** The two meters of one station, with their scale. */
@Composable
internal fun Meters(levels: Levels?, at: Long) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Meter(stringResource(R.string.stations_left), levels?.peakLeft, levels?.rmsLeft, at)
        Meter(stringResource(R.string.stations_right), levels?.peakRight, levels?.rmsRight, at)
        Scale()
    }
}
