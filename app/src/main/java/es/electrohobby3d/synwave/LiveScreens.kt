// =============================================================================
// SYNWAVE - LiveScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The live readings on the status page. Nothing here sends anything.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

@Composable
private fun Plain(text: String) {
    Text(text, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun SubHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth())
}

/** A value with its unit, or the words that say there is none. */
@Composable
private fun shown(value: String?, unit: String = ""): String =
    if (value == null) stringResource(R.string.not_available) else if (unit.isEmpty()) value else "$value $unit"

@Composable
private fun yesNo(value: Boolean?): String = stringResource(
    when (value) {
        true -> R.string.answer_yes
        false -> R.string.answer_no
        null -> R.string.not_available
    },
)

/** The quality and, when it is not a real reading, the word that says so. */
@Composable
private fun marks(quality: String, simulated: Boolean): String {
    val word = said("quality", quality)
    return if (simulated) word + ", " + stringResource(R.string.simulated_mark) else word
}

@Composable
private fun Item(name: String, value: String) {
    Plain("$name: $value")
}

@Composable
private fun Item(name: Int, value: String) {
    Item(stringResource(name), value)
}

@Composable
fun LiveReadings(station: StationController, fresh: Boolean) {
    val language = stringResource(R.string.catalog_language)
    val catalog = station.catalog
    val meters = featureOn(Feature.METERS)
    fun name(id: String) = catalog?.name(id, language) ?: id

    Heading(R.string.telemetry)
    val readingsFresh = fresh && station.readingsFresh()
    if (station.readings.isEmpty()) Plain(stringResource(R.string.not_available))
    grouped(station.readings, catalog).forEach { (group, readings) ->
        if (group != null) SubHeading(catalog?.groupName(group, language) ?: group)
        readings.forEach { reading ->
            val quantity = catalog?.quantity(reading.metric)
            val value = when {
                reading.value == null -> shown(null)
                quantity?.type == "flag" -> yesNo(reading.value.toDoubleOrNull()?.let { it != 0.0 })
                quantity?.type == "enum" -> quantity.values[reading.value] ?: reading.value
                else -> shown(reading.value, reading.unit)
            }
            val label = name(reading.metric) + (reading.instance?.let { " ($it)" } ?: "")
            Plain("$label: $value [${marks(shownQuality(reading.quality, readingsFresh), reading.simulated)}]")
        }
    }

    station.fm.forEach { fm ->
        Heading(stringResource(R.string.fm_channel, fm.channel))
        Plain(marks(shownQuality(fm.quality, fresh && station.fmFresh()), fm.simulated))
        Item(R.string.frequency, shown(fm.frequencyHz?.let(::megahertz)))
        Item(R.string.on_air, yesNo(fm.onAir))
        Item(R.string.audio_input, shown(fm.source))
        Item(name("fm.audio_level_left"), shown(fm.levelLeft, "dBFS"))
        Item(name("fm.audio_level_right"), shown(fm.levelRight, "dBFS"))
        if (meters) {
            val live = fresh && station.fmFresh()
            LevelMeter(name("fm.audio_level_left"), fm.levelLeft?.toDoubleOrNull()?.takeIf { live }, "fm:${fm.channel}:audio".takeIf { live }, 0)
            LevelMeter(name("fm.audio_level_right"), fm.levelRight?.toDoubleOrNull()?.takeIf { live }, "fm:${fm.channel}:audio".takeIf { live }, 1)
        }
        if (featureOn(Feature.FM_METERS)) FmBars(fm, fresh && station.fmFresh())
        Item(R.string.preemphasis, shown(fm.preemphasisUs, "µs"))
        Item(R.string.stereo, yesNo(fm.stereo))
        Item(R.string.limiter, yesNo(fm.limiter))
        Item(name("fm.deviation_peak"), shown(fm.deviationPeakHz, "Hz"))
        Item(name("fm.pilot_deviation"), shown(fm.pilotDeviationHz, "Hz"))
        Item(name("fm.rds_deviation"), shown(fm.rdsDeviationHz, "Hz"))
        Item(name("fm.mpx_power"), shown(fm.mpxPowerDbr, "dBr"))
        Item("RDS", yesNo(fm.rdsEnabled))
        Item("PI", shown(fm.pi))
        Item("PS", shown(fm.ps))
        Item("RT", shown(fm.rt))
        Item("PTY", shown(fm.pty))
    }

    station.dab.forEach { dab ->
        Heading(stringResource(R.string.dab_channel, dab.channel))
        Plain(marks(shownQuality(dab.quality, fresh && station.dabFresh()), dab.simulated))
        Item(R.string.dab_block, shown(dab.block))
        Item(R.string.frequency, shown(dab.frequencyHz?.let(::megahertz)))
        Item(R.string.on_air, yesNo(dab.onAir))
        Item(R.string.ensemble, shown(dab.ensemble?.let { label -> label + (dab.eid?.let { " ($it)" } ?: "") }))
        Item(name("dab.capacity_used"), shown(dab.usedCu?.let { used -> used + (dab.totalCu?.let { " / $it" } ?: "") }, "CU"))
        SubHeading(stringResource(R.string.dab_services))
        if (dab.services.isEmpty()) Plain(stringResource(R.string.not_available))
        dab.services.forEach { service ->
            Plain("${service.label}: ${shown(service.bitrateKbps, "kbit/s")} · L ${shown(service.levelLeft, "dBFS")} · R ${shown(service.levelRight, "dBFS")}")
            if (meters) {
                val live = fresh && station.dabFresh()
                LevelMeter(service.label + " L", service.levelLeft?.toDoubleOrNull()?.takeIf { live }, service.liveId?.takeIf { live }, 0)
                LevelMeter(service.label + " R", service.levelRight?.toDoubleOrNull()?.takeIf { live }, service.liveId?.takeIf { live }, 1)
            }
        }
        Item("FIC CRC", shown(dab.ficCrcErrors))
        Item(R.string.msc_uncorrected, shown(dab.mscUncorrected))
        SubHeading("ETI")
        Item(R.string.output_active, yesNo(dab.etiActive))
        Item(R.string.frames, shown(dab.etiFrames))
        Item(R.string.crc_errors, shown(dab.etiCrcErrors))
        Item(name("dab.lost_frames"), shown(dab.etiLostFrames))
        SubHeading("EDI")
        Item(R.string.output_active, yesNo(dab.ediActive))
        Item(R.string.destination, shown(dab.ediDestination))
        Item(R.string.packets, shown(dab.ediPackets))
        Item(name("dab.edi_lost_packets"), shown(dab.ediLostPackets))
        SubHeading("TIST")
        Item(R.string.output_active, yesNo(dab.tistPresent))
        Item(R.string.tist_offset, shown(dab.tistOffsetMs, "ms"))
    }
}
