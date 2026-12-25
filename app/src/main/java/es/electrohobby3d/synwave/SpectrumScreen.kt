// =============================================================================
// SYNWAVE - SpectrumScreen.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The spectrum and the waterfall of the receive-only analyzer, its markers, the signals it found and its tuning.
package es.electrohobby3d.synwave

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.electrohobby3d.synwave.model.*
import kotlinx.coroutines.delay
import java.util.Locale

private const val PERIOD_MS = 2_000L
private const val MARKERS_MAX = 4
private const val FLOOR_DBFS = -100.0
private const val TOP_DBFS = 0.0

private fun megahertz(hz: Double): String = String.format(Locale.getDefault(), "%.3f MHz", hz / 1e6)

private fun decibels(value: Double): String = String.format(Locale.getDefault(), "%.1f", value)

/** 0 at the floor of the drawing, 1 at its top. */
private fun height(level: Double): Float = ((level - FLOOR_DBFS) / (TOP_DBFS - FLOOR_DBFS)).coerceIn(0.0, 1.0).toFloat()

@Composable
fun SpectrumPage(analyzer: AnalyzerController, mayTune: Boolean) {
    LaunchedEffect(analyzer) {
        while (true) {
            analyzer.refresh()
            delay(PERIOD_MS)
        }
    }
    analyzer.notice?.let { Text(stringResource(noticeText(it), analyzer.detail)) }
    val summary = analyzer.summary ?: return
    if (!summary.enabled) {
        Text(stringResource(R.string.analyzer_none))
        return
    }
    Text(stringResource(R.string.analyzer_receive_only))
    if (summary.link != "ok") {
        Text(stringResource(R.string.analyzer_no_link), color = MaterialTheme.colorScheme.error)
        return
    }
    if (summary.simulated == true) Text(stringResource(R.string.simulated_data), color = MaterialTheme.colorScheme.error)
    if (summary.stale) Text(stringResource(R.string.data_old), color = MaterialTheme.colorScheme.error)
    var markers by rememberSaveable { mutableStateOf(longArrayOf()) }
    val spectrum = analyzer.spectrum
    if (spectrum == null) {
        Text(stringResource(R.string.analyzer_waiting))
    } else {
        Trace(spectrum, markers) { at -> markers = (markers.toList() + at).takeLast(MARKERS_MAX).toLongArray() }
        Text("${megahertz(spectrum.firstHz)} – ${megahertz(spectrum.lastHz)}")
        Text(stringResource(R.string.analyzer_scale, decibels(FLOOR_DBFS), decibels(TOP_DBFS)))
        spectrum.bands.forEach { Text("${it.name}: ${megahertz(it.startHz.toDouble())} – ${megahertz(it.stopHz.toDouble())}") }
        Waterfall(analyzer.waterfall)
        Heading(R.string.analyzer_markers)
        Text(stringResource(R.string.analyzer_tap))
        var first: Double? = null
        markers.forEachIndexed { index, frequency ->
            val level = spectrum.levelAt(frequency)
            if (index == 0) first = level
            val words = if (level == null) stringResource(R.string.state_unknown) else "${decibels(level)} dBFS"
            val reference = first
            val difference = if (index > 0 && level != null && reference != null) " (Δ ${decibels(level - reference)} dB)" else ""
            Text("M${index + 1} ${megahertz(frequency.toDouble())}: $words$difference")
        }
        if (markers.isNotEmpty()) TextButton(onClick = { markers = longArrayOf() }) { Text(stringResource(R.string.analyzer_clear_markers)) }
    }
    if (featureOn(Feature.ANALYZER_FM)) analyzer.fm?.let { AnalyzerFmBars(it) }
    if (summary.signals.isNotEmpty()) {
        Heading(R.string.analyzer_signals)
        summary.signals.forEach { signal ->
            val snr = signal.snrDb?.let { ", SNR ${decibels(it)} dB" }.orEmpty()
            val name = if (signal.name.isEmpty()) "" else " ${signal.name}"
            Text("${megahertz(signal.frequencyHz.toDouble())}$name: ${decibels(signal.peakDbfs)} dBFS$snr", modifier = Modifier.fillMaxWidth())
        }
    }
    val tuning = summary.tuning ?: return
    Heading(R.string.analyzer_tuning)
    Text("${megahertz(tuning.frequencyHz.toDouble())}, ${decibels(tuning.gainDb)} dB")
    if (!tuning.tunable) {
        Text(stringResource(R.string.analyzer_not_tunable))
    } else if (!mayTune) {
        Text(stringResource(R.string.analyzer_tune_role))
    } else {
        var frequency by rememberSaveable { mutableStateOf("") }
        var gain by rememberSaveable { mutableStateOf("") }
        PlainField(frequency, { frequency = it.take(12) }, stringResource(R.string.analyzer_frequency))
        PlainField(gain, { gain = it.take(5) }, stringResource(R.string.analyzer_gain))
        val hz = parseMegahertz(frequency)
        val db = parseGain(gain)
        Button(enabled = hz != null && (gain.isBlank() || db != null), onClick = { hz?.let { analyzer.tune(it, db) } }) {
            Text(stringResource(R.string.analyzer_tune))
        }
    }
}

/** Live level, with the average and the maximum held behind it; the markers are lines. A tap puts a marker. */
@Composable
private fun Trace(spectrum: Spectrum, markers: LongArray, onMark: (Long) -> Unit) {
    val live = MaterialTheme.colorScheme.primary
    val held = MaterialTheme.colorScheme.onSurfaceVariant
    val mean = MaterialTheme.colorScheme.onSurface
    val grid = MaterialTheme.colorScheme.outlineVariant
    val description = stringResource(R.string.analyzer_spectrum)
    val current by androidx.compose.runtime.rememberUpdatedState(spectrum)
    val mark by androidx.compose.runtime.rememberUpdatedState(onMark)
    Canvas(
        Modifier.fillMaxWidth().height(220.dp).semantics { contentDescription = description }.pointerInput(Unit) {
            detectTapGestures { at -> mark((current.firstHz + (current.lastHz - current.firstHz) * (at.x / size.width)).toLong()) }
        },
    ) {
        for (step in 0..4) {
            val y = size.height * step / 4f
            drawLine(grid, Offset(0f, y), Offset(size.width, y))
        }
        fun trace(levels: List<Double>, colour: Color, width: Float) {
            if (levels.size < 2) return
            val path = Path()
            val columns = size.width.toInt().coerceIn(2, levels.size)
            for (column in 0 until columns) {
                // The strongest level of each column, so a narrow signal is not lost between two points.
                val from = column * levels.size / columns
                val to = maxOf(from + 1, (column + 1) * levels.size / columns)
                var top = levels[from]
                for (i in from + 1 until to) top = maxOf(top, levels[i])
                val x = size.width * column / (columns - 1)
                val y = size.height * (1f - height(top))
                if (column == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, colour, style = Stroke(width))
        }
        trace(spectrum.maxHold, held, 1.5f)
        trace(spectrum.average, mean, 1.5f)
        trace(spectrum.levels, live, 3f)
        markers.forEach { frequency ->
            val x = (size.width * ((frequency - spectrum.firstHz) / (spectrum.lastHz - spectrum.firstHz))).toFloat()
            if (x >= 0f && x <= size.width) drawLine(mean, Offset(x, 0f), Offset(x, size.height), 2f)
        }
    }
    Text(stringResource(R.string.analyzer_legend))
}

/** One line for each reading, the newest at the top: the stronger the level, the nearer to the accent of the theme. */
@Composable
private fun Waterfall(rows: List<List<Double>>) {
    if (rows.isEmpty()) return
    val cold = MaterialTheme.colorScheme.surfaceVariant
    val warm = MaterialTheme.colorScheme.primary
    val hot = MaterialTheme.colorScheme.onBackground
    val description = stringResource(R.string.analyzer_waterfall)
    Canvas(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = description }) {
        val line = size.height / 60f
        rows.forEachIndexed { row, levels ->
            if (levels.isEmpty()) return@forEachIndexed
            val cell = size.width / levels.size
            levels.forEachIndexed { column, level ->
                val at = height(level)
                val colour = if (at < 0.6f) lerp(cold, warm, at / 0.6f) else lerp(warm, hot, (at - 0.6f) / 0.4f)
                drawRect(colour, Offset(column * cell, row * line), Size(cell + 1f, line + 1f))
            }
        }
    }
}
