// =============================================================================
// SYNWAVE - Stations.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The DAB+ streaming stations of the server computer. They are added in SYNWAVE-STUDIO; here they are read and heard, and
// their network settings can be changed. Nothing here talks to the network and nothing leads to a transmission.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONObject

/** Left and right, peak and RMS in dBFS; null is a level the service does not give. */
data class Levels(val peakLeft: Double?, val peakRight: Double?, val rmsLeft: Double?, val rmsRight: Double?)

data class StationAlarm(val code: String, val severity: String, val station: Int?)

/** [source] is what feeds the multiplex: main, backup, file, silence, external or off. [dls] is the text on the receiver. */
data class StreamStation(
    val id: Int,
    val name: String,
    val label: String,
    val serviceId: String,
    val bitrateKbps: String?,
    val source: String,
    val title: String,
    val dls: String,
    val levels: Levels?,
    val alarms: List<StationAlarm>,
    /** "zmq|tcp|udp:ADDRESS:PORT" of an encoder of the user; empty for none. */
    val externalEncoder: String = "",
    /** What the certificate check of its https addresses covers: verified, address_only (HLS), off or none; empty when not said. */
    val certificate: String = "",
    /** The encoder chosen for the station, empty for the general one, and the one that codes it now. */
    val encoder: String = "",
    val encoderInUse: String = "",
    val psyModel: String = "",
    val codec: String = "dab+",
    val channelMode: String = "stereo",
    /** The DAB language code of the service; null when the service does not say. */
    val language: Int? = null,
    /** The loudness leveller asked for (empty for the general one) and what levels it now. */
    val leveller: String = "",
    val levellerInUse: String = "",
)

data class StationsReport(
    val channel: String,
    val encoder: String,
    val ensembleId: String,
    val ensembleLabel: String,
    val capacityUsed: String?,
    val capacityTotal: String?,
    val chainState: String?,
    val chainFrames: String?,
    val alarms: List<StationAlarm>,
    val stations: List<StreamStation>,
    /** How an external encoder can reach the multiplexer; empty when the service takes none. */
    val externalInputs: List<String> = emptyList(),
    /** The network settings of this multiplex; null when the service does not report them. */
    val network: NetSettings? = null,
    val encoders: Encoders = Encoders(null, emptyList(), ""),
    /** Null with a station service that has no choice of leveller. */
    val levellers: Levellers? = null,
    val multiplex: MultiplexOutput? = null,
)

/** [enabled] is false when the server has no station service set up. */
/** [mayEdit] and [mayNetwork] are the switches of the server: a function that is off is refused there. */
data class StationsView(val enabled: Boolean, val report: StationsReport?, val mayEdit: Boolean = true, val mayNetwork: Boolean = true, val mayOutput: Boolean = true, val maySetups: Boolean = true)

private fun JSONObject.decibels(name: String): Double? = if (isNull(name)) null else optDouble(name).takeIf { !it.isNaN() }

private fun stationAlarms(data: JSONObject): List<StationAlarm> =
    data.optJSONArray("alarms").map { StationAlarm(it.optString("code"), it.optString("severity"), it.longOrNull("station")?.toInt()) }

fun stationsOf(data: JSONObject): StationsView {
    val report = data.optJSONObject("report")?.let { all ->
        val ensemble = all.optJSONObject("ensemble")
        val capacity = all.optJSONObject("capacity")
        val chain = all.optJSONObject("chain")
        StationsReport(
            all.optString("channel"), all.optString("encoder"), ensemble?.textOrNull("id").orEmpty(), ensemble?.textOrNull("label").orEmpty(),
            capacity?.textOrNull("used"), capacity?.textOrNull("total"), chain?.textOrNull("state"), chain?.textOrNull("frames"),
            stationAlarms(all),
            all.optJSONArray("stations").map { one ->
                val levels = one.optJSONObject("levels")?.let {
                    Levels(it.decibels("peak_l"), it.decibels("peak_r"), it.decibels("rms_l"), it.decibels("rms_r"))
                }
                StreamStation(
                    one.optInt("id"), one.optString("name"), one.textOrNull("label").orEmpty(), one.textOrNull("sid").orEmpty(),
                    one.textOrNull("bitrate_kbps"), one.textOrNull("on_air") ?: "off", one.textOrNull("title").orEmpty(),
                    one.textOrNull("label_on_air").orEmpty(), levels, stationAlarms(one), one.textOrNull("external_encoder").orEmpty(),
                    one.textOrNull("tls").orEmpty(), one.textOrNull("encoder").orEmpty(), one.textOrNull("encoder_in_use").orEmpty(),
                    one.textOrNull("psy_model").orEmpty(), one.textOrNull("codec") ?: "dab+", one.textOrNull("channel_mode") ?: "stereo",
                    one.longOrNull("language")?.toInt(),
                    one.textOrNull("leveller").orEmpty(), one.textOrNull("leveller_in_use").orEmpty(),
                )
            },
            all.optJSONArray("external_inputs").let { kinds ->
                (0 until (kinds?.length() ?: 0)).map { kinds!!.optString(it) }.filter { it in EXTERNAL_KINDS }
            },
            netOf(all.optJSONObject("network")),
            encodersOf(all),
            levellersOf(all),
            multiplexOutputOf(all),
        )
    }
    val switches = data.optJSONObject("switches")
    return StationsView(
        data.optBoolean("enabled"), report, switches?.optBoolean("edit", true) != false, switches?.optBoolean("network", true) != false,
        switches?.optBoolean("output", true) != false, switches?.optBoolean("setups", true) != false,
    )
}

/** The levels a meter may draw: none once the reading has stopped arriving, so an old one is never shown as live. */
fun shownLevels(station: StreamStation, fresh: Boolean): Levels? = station.levels?.takeIf { fresh }

/** The bottom of the level meters. */
const val METER_FLOOR_DB = -60.0

/** From here up a meter turns amber, and from here up red, as on the screen of the equipment. */
const val METER_AMBER_DB = -18.0
const val METER_RED_DB = -9.0

/** The numbers under the meters. */
val METER_MARKS = listOf(-60, -36, -18, -9, 0)

/** Where a level stands on a meter, from 0 to 1. */
fun meterFill(db: Double?): Float = if (db == null) 0f else ((db - METER_FLOOR_DB) / -METER_FLOOR_DB).coerceIn(0.0, 1.0).toFloat()

/** The audio of a station as the server sends it: signed 16 bit, little endian, 48 kHz, two channels. */
const val AUDIO_RATE = 48_000
const val FRAME_BYTES = 4

/** Cuts what arrives into whole frames and keeps the rest for the next piece, so the channels never swap. */
class FrameCutter {
    private var kept = ByteArray(0)

    fun cut(piece: ByteArray, length: Int = piece.size): ByteArray {
        val all = kept + piece.copyOf(length)
        val whole = all.size - all.size % FRAME_BYTES
        kept = all.copyOfRange(whole, all.size)
        return all.copyOf(whole)
    }
}

/** Plays one station at a time. [start] answers through [ended], once, with true when the audio could not be played. */
interface StationPlayer {
    fun start(target: Target, bearer: String, station: Int, ended: (failed: Boolean) -> Unit)

    fun stop()

    companion object {
        val NONE = object : StationPlayer {
            override fun start(target: Target, bearer: String, station: Int, ended: (failed: Boolean) -> Unit) = ended(true)

            override fun stop() = Unit
        }
    }
}
