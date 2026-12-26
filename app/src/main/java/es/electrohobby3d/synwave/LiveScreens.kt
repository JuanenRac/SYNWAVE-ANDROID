// =============================================================================
// SYNWAVE - LiveScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The live readings on the status page. Nothing here sends anything.
package es.electrohobby3d.synwave

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import es.electrohobby3d.synwave.model.Tone
import es.electrohobby3d.synwave.model.Trail
import es.electrohobby3d.synwave.model.fractionOf
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.model.shows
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

@Composable
private fun Item(name: String, value: String) {
    Line(name, value)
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
    // What has been read since the page was opened, for the small charts.
    val trail = remember { Trail() }
    var round by remember { mutableIntStateOf(0) }
    LaunchedEffect(station.readings) {
        val live = fresh && station.readingsFresh()
        station.readings.forEach { trail.add("${it.metric}#${it.instance.orEmpty()}", it.value?.toDoubleOrNull()?.takeIf { live }) }
        round++
    }

    Heading(R.string.telemetry)
    val readingsFresh = fresh && station.readingsFresh()
    if (station.readings.isEmpty()) Plain(stringResource(R.string.not_available))
    val unit = LocalUnit.current
    // A quantity belongs to the band its identifier starts with.
    val ofUnit = station.readings.filter { shows(unit, it.metric.substringBefore('.').takeIf { band -> band == "fm" || band == "dab" }) }
    grouped(ofUnit, catalog).forEach { (group, readings) ->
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
            Plain("$label: $value [${said("quality", shownQuality(reading.quality, readingsFresh))}]")
            if (round > 0 && quantity?.type != "flag" && quantity?.type != "enum") {
                Sparkline(trail.of("${reading.metric}#${reading.instance.orEmpty()}"), label + ": " + stringResource(R.string.vis_since_open))
            }
        }
    }

    if (shows(unit, "fm")) station.fm.forEach { fm ->
        Heading(stringResource(R.string.fm_channel, fm.channel))
        Plain(said("quality", shownQuality(fm.quality, fresh && station.fmFresh())))
        val here = fresh && station.fmFresh()
        SignalPath(
            listOf(
                PathBlock(
                    pageIcon(Page.SPECTRUM), stringResource(R.string.audio_input), shown(fm.source),
                    if (here && fm.source != null) Tone.GOOD else Tone.IDLE,
                    listOf(name("fm.audio_level_left") + ": " + shown(fm.levelLeft, "dBFS"), name("fm.audio_level_right") + ": " + shown(fm.levelRight, "dBFS")),
                    here && fm.source != null,
                ),
                PathBlock(
                    pageIcon(Page.RDS), "RDS · " + stringResource(R.string.stereo) + ": " + yesNo(fm.stereo), shown(fm.ps), if (here) Tone.GOOD else Tone.IDLE,
                    listOf("PI: " + shown(fm.pi), "PTY: " + shown(fm.pty), "RT: " + shown(fm.rt), stringResource(R.string.limiter) + ": " + yesNo(fm.limiter)),
                    here && fm.onAir == true, Page.RDS,
                ),
                PathBlock(
                    pageIcon(Page.BROADCAST), stringResource(R.string.on_air) + ": " + yesNo(fm.onAir), shown(fm.frequencyHz?.let(::megahertz)),
                    if (here && fm.onAir == true) Tone.GOOD else Tone.IDLE,
                    listOf(name("fm.deviation_peak") + ": " + shown(fm.deviationPeakHz, "Hz"), name("fm.mpx_power") + ": " + shown(fm.mpxPowerDbr, "dBr")),
                    page = Page.BROADCAST,
                ),
            ),
        )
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

    if (shows(unit, "dab")) station.dab.forEach { dab ->
        Heading(stringResource(R.string.dab_channel, dab.channel))
        Plain(said("quality", shownQuality(dab.quality, fresh && station.dabFresh())))
        Item(R.string.dab_block, shown(dab.block))
        Item(R.string.frequency, shown(dab.frequencyHz?.let(::megahertz)))
        Item(R.string.on_air, yesNo(dab.onAir))
        Item(R.string.ensemble, shown(dab.ensemble?.let { label -> label + (dab.eid?.let { " ($it)" } ?: "") }))
        Item(name("dab.capacity_used"), shown(dab.usedCu?.let { used -> used + (dab.totalCu?.let { " / $it" } ?: "") }, "CU"))
        val here = fresh && station.dabFresh()
        val filled = fractionOf(dab.usedCu?.toDoubleOrNull(), dab.totalCu?.toDoubleOrNull())
        if (filled != null && here) {
            RingGauge(filled, "${(filled * 100).toInt()} %", name("dab.capacity_used"), if (filled > 0.95f) Tone.WARN else Tone.IDLE, Modifier.fillMaxWidth())
        }
        SignalPath(
            listOf(
                PathBlock(
                    pageIcon(Page.STATIONS), stringResource(R.string.dab_services), dab.services.size.toString(),
                    if (here && dab.services.isNotEmpty()) Tone.GOOD else Tone.IDLE,
                    dab.services.map { it.label + ": " + shown(it.bitrateKbps, "kbit/s") }, here && dab.services.isNotEmpty(),
                ),
                PathBlock(
                    pageIcon(Page.NODES), stringResource(R.string.ensemble), shown(dab.ensemble), if (here) Tone.GOOD else Tone.IDLE,
                    listOf(name("dab.capacity_used") + ": " + shown(dab.usedCu, "CU")), here && dab.etiActive == true,
                ),
                PathBlock(
                    pageIcon(Page.NETWORK), "ETI · EDI", "ETI " + yesNo(dab.etiActive) + " · EDI " + yesNo(dab.ediActive),
                    if (here && (dab.etiActive == true || dab.ediActive == true)) Tone.GOOD else Tone.IDLE,
                    listOf(
                        stringResource(R.string.frames) + ": " + shown(dab.etiFrames), stringResource(R.string.crc_errors) + ": " + shown(dab.etiCrcErrors),
                        stringResource(R.string.destination) + ": " + shown(dab.ediDestination), stringResource(R.string.packets) + ": " + shown(dab.ediPackets),
                    ),
                    here && dab.onAir == true,
                ),
                PathBlock(
                    pageIcon(Page.BROADCAST), stringResource(R.string.on_air) + ": " + yesNo(dab.onAir), shown(dab.block),
                    if (here && dab.onAir == true) Tone.GOOD else Tone.IDLE,
                    listOf(stringResource(R.string.frequency) + ": " + shown(dab.frequencyHz?.let(::megahertz))), page = Page.BROADCAST,
                ),
            ),
        )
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
