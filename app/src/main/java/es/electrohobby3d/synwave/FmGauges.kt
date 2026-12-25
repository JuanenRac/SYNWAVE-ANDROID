// =============================================================================
// SYNWAVE - FmGauges.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The figures of an FM signal drawn as bars with their zones.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.util.Locale

private val NORMAL = Color(0xFF2E9E4F)
private val NEAR = Color(0xFFD9A020)
private val OVER = Color(0xFFD13438)

/** One figure: its words and its bar. Without a value the bar stays empty. */
@Composable
internal fun FigureBar(name: String, value: Double?, unit: String, scale: FigureScale, decimals: Int = 1) {
    val words = name + ": " + if (value == null) stringResource(R.string.not_available) else String.format(Locale.getDefault(), "%.${decimals}f %s", value, unit)
    Text(words, modifier = Modifier.fillMaxWidth())
    val track = MaterialTheme.colorScheme.surfaceVariant
    val mark = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.fillMaxWidth().height(10.dp).semantics { contentDescription = words }) {
        drawRect(track)
        if (value != null) {
            val colour = when (scale.zone(value)) {
                2 -> OVER
                1 -> NEAR
                else -> NORMAL
            }
            drawRect(colour, size = Size(size.width * scale.fill(value), size.height))
        }
        val x = size.width * scale.fill(scale.red)
        drawLine(mark, Offset(x, 0f), Offset(x, size.height), 2f)
    }
}

/** What the unit generates: deviation, pilot, RDS and multiplex power of one FM chain. Old readings are not drawn. */
@Composable
internal fun FmBars(fm: FmChannel, live: Boolean) {
    fun kilo(hz: String?): Double? = hz?.toDoubleOrNull()?.takeIf { live }?.div(1_000.0)
    FigureBar(stringResource(R.string.fm_deviation), kilo(fm.deviationPeakHz), "kHz", DEVIATION_SCALE)
    FigureBar(stringResource(R.string.fm_pilot), kilo(fm.pilotDeviationHz), "kHz", PILOT_SCALE, 2)
    FigureBar("RDS", kilo(fm.rdsDeviationHz), "kHz", RDS_SCALE, 2)
    FigureBar(stringResource(R.string.fm_mpx_power), fm.mpxPowerDbr?.toDoubleOrNull()?.takeIf { live }, "dBr", MPX_SCALE)
}

/** What the analyzer hears on the air. Reception only. */
@Composable
internal fun AnalyzerFmBars(fm: AnalyzerFm) {
    Heading(R.string.analyzer_fm_title)
    if (fm.status != "ok") {
        Text(stringResource(R.string.analyzer_fm_none, fm.status))
        return
    }
    if (fm.simulated) Text(stringResource(R.string.simulated_data), color = MaterialTheme.colorScheme.error)
    if (fm.stale) Text(stringResource(R.string.data_old), color = MaterialTheme.colorScheme.error)
    val live = !fm.stale
    FigureBar(stringResource(R.string.fm_deviation), fm.peakDeviationHz?.takeIf { live }?.div(1_000.0), "kHz", DEVIATION_SCALE)
    FigureBar(stringResource(R.string.fm_pilot), fm.pilotDeviationHz?.takeIf { live }?.div(1_000.0), "kHz", PILOT_SCALE, 2)
    FigureBar(stringResource(R.string.fm_mpx_power), fm.mpxPowerDbr?.takeIf { live }, "dBr", MPX_SCALE)
    if (fm.overDeviation == true) Text(stringResource(R.string.analyzer_over_deviation), color = MaterialTheme.colorScheme.error)
    if (fm.pi.isNotEmpty() || fm.ps.isNotEmpty()) Text("RDS PI ${fm.pi.ifEmpty { "-" }} · PS ${fm.ps.ifEmpty { "-" }}")
}
