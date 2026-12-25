// =============================================================================
// SYNWAVE - StationMeters.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Level meters as in a studio, the same as on the screen of the equipment: a segmented dBFS scale with green, amber and
// red zones, the average solid, the peak above it and the held peak as one segment. The bar moves on every frame between
// the readings (model/Meter.kt).
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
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

private val FACE = Color(0xFF050506)
private val GREEN = Color(0xFF27C46B)
private val AMBER = Color(0xFFFFB000)
private val RED = Color(0xFFFF2A3C)
private val DARK = Color(0xFF6B7077)

private fun zoneColour(segment: Int): Color {
    val start = segmentStart(segment)
    return if (start >= METER_RED_DB) RED else if (start >= METER_AMBER_DB) AMBER else GREEN
}

/** The segmented bar of one channel; without a reading it is dark. */
@Composable
private fun SegmentBar(peak: Double?, rms: Double?) {
    val motion = remember { Ballistics() }
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(peak, rms) {
        var last = withFrameMillis { it }
        do {
            val now = withFrameMillis { it }
            motion.step(peak, rms, now - last)
            last = now
            frame++
        } while (!motion.still)
    }
    // The words beside it say the same, so the bar is not read out.
    Canvas(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(3.dp)).clearAndSetSemantics { }) {
        frame // read so that each step draws again
        drawRect(FACE)
        val lit = if (motion.present) segmentsOf(motion.peak) else 0
        val filled = if (motion.present) minOf(lit, segmentsOf(motion.average)) else 0
        val held = if (motion.present) segmentsOf(motion.hold) - 1 else -1
        val step = size.width / METER_SEGMENTS
        val inset = 2.dp.toPx()
        for (i in 0 until METER_SEGMENTS) {
            val alpha = when {
                i < filled || i == held -> 1f
                i < lit -> 0.66f
                else -> 0.14f
            }
            drawRect(
                (if (motion.present) zoneColour(i) else DARK).copy(alpha = alpha),
                Offset(step * i + 0.5f, inset), Size(maxOf(1f, step - 1.5f), size.height - 2 * inset),
            )
        }
    }
}

/** One channel: its name and numbers, and the bar under them. */
@Composable
private fun Meter(name: String, readPeak: Double?, readRms: Double?, id: String?, side: Int) {
    // the level stream, where it says something, is newer than the reading of the page
    val newer = id?.let { LocalLevels.current?.meter(it) }
    val peak = if (newer != null) newer.peak[side] else readPeak
    val rms = if (newer != null) newer.rms[side] else readRms
    fun number(value: Double?) = value?.let { String.format(Locale.getDefault(), "%.0f", it) }
    val none = stringResource(R.string.stations_no_level)
    val words = if (peak == null && rms == null) none else stringResource(R.string.stations_level, number(peak) ?: "—", number(rms) ?: "—")
    Text("$name · $words", style = MaterialTheme.typography.bodySmall)
    SegmentBar(peak, rms)
}

/** One level in dBFS; dark when the server gave none. */
@Composable
internal fun LevelMeter(name: String, db: Double?, id: String? = null, side: Int = 0) {
    val newer = id?.let { LocalLevels.current?.meter(it) }
    if (newer != null) {
        Meter(name, newer.peak[side], newer.rms[side], null, side)
        return
    }
    val words = db?.let { String.format(Locale.getDefault(), "%.0f dBFS", it) } ?: stringResource(R.string.stations_no_level)
    Text("$name · $words", style = MaterialTheme.typography.bodySmall)
    SegmentBar(db, db)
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
internal fun Meters(levels: Levels?, id: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Meter(stringResource(R.string.stations_left), levels?.peakLeft, levels?.rmsLeft, id, 0)
        Meter(stringResource(R.string.stations_right), levels?.peakRight, levels?.rmsRight, id, 1)
        Scale()
    }
}
