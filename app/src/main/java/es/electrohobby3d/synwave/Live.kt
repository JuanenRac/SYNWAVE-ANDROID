// =============================================================================
// SYNWAVE - Live.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The live readings of SYNWAVE-SERVER, only read. A value the server does not give stays null: none is made up here.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONObject
import java.math.BigDecimal

/** The qualities that come with a value; with any other the value is not available. */
private val WITH_VALUE = setOf("VALID", "STALE")

/** Only this origin is a real reading; everything else is shown as simulated. */
private const val REAL = "HARDWARE"

private fun plain(value: String): String = value.toBigDecimalOrNull()?.let(BigDecimal::toPlainString) ?: value

/** The quality to show: a good reading that no longer arrives is old. */
fun shownQuality(quality: String, fresh: Boolean): String = if (!fresh && quality == "VALID") "STALE" else quality

data class Reading(
    val metric: String,
    val instance: String?,
    val value: String?,
    val unit: String,
    val quality: String,
    val simulated: Boolean,
)

fun readingsOf(data: JSONObject): List<Reading> = data.optJSONArray("readings").map {
    val quality = it.optString("quality")
    Reading(
        it.optString("metric_id"), it.textOrNull("instance"), it.textOrNull("value")?.takeIf { quality in WITH_VALUE }?.let(::plain),
        it.optString("unit"), quality, it.optString("origin") != REAL,
    )
}

/** One quantity of the catalog of the server, with its names by language. */
data class Quantity(
    val id: String,
    val group: String,
    val type: String,
    val names: Map<String, String>,
    val values: Map<String, String>,
) {
    fun name(language: String): String = names[language] ?: names["en"] ?: id
}

data class Catalog(val groups: Map<String, Map<String, String>>, val quantities: List<Quantity>) {
    private val byId = quantities.associateBy { it.id }

    fun quantity(id: String): Quantity? = byId[id]

    fun name(id: String, language: String): String = byId[id]?.name(language) ?: id

    fun groupName(group: String, language: String): String = groups[group]?.let { it[language] ?: it["en"] } ?: group
}

private fun texts(data: JSONObject?): Map<String, String> = data?.keys()?.asSequence()?.associateWith { data.optString(it) } ?: emptyMap()

fun catalogOf(data: JSONObject): Catalog {
    val groups = data.optJSONObject("groups")
    return Catalog(
        groups?.keys()?.asSequence()?.associateWith { texts(groups.optJSONObject(it)) } ?: emptyMap(),
        data.optJSONArray("quantities").map {
            Quantity(it.optString("id"), it.optString("group"), it.optString("type"), texts(it.optJSONObject("names")), texts(it.optJSONObject("values")))
        },
    )
}

/** The readings by group, in the order of the catalog; those it does not know come last, without a group. */
fun grouped(readings: List<Reading>, catalog: Catalog?): List<Pair<String?, List<Reading>>> {
    if (catalog == null) return if (readings.isEmpty()) emptyList() else listOf(null to readings)
    val order = catalog.quantities.withIndex().associate { it.value.id to it.index }
    return readings.sortedBy { order[it.metric] ?: Int.MAX_VALUE }
        .groupBy { catalog.quantity(it.metric)?.group }
        .toList()
}

/** A number or a text of a snapshot, null when the server does not know it or the snapshot is not usable. */
private class Snapshot(private val usable: Boolean, private val data: JSONObject?) {
    fun text(name: String): String? = if (usable) data?.textOrNull(name)?.let(::plain) else null
    fun flag(name: String): Boolean? = if (usable && data != null && data.has(name) && !data.isNull(name)) data.optBoolean(name) else null
    fun number(name: String): Long? = if (usable) data?.longOrNull(name) else null
    fun part(name: String): Snapshot = Snapshot(usable, data?.optJSONObject(name))
}

data class FmChannel(
    val channel: Int,
    val quality: String,
    val simulated: Boolean,
    val frequencyHz: Long?,
    val onAir: Boolean?,
    val source: String?,
    val levelLeft: String?,
    val levelRight: String?,
    val preemphasisUs: String?,
    val stereo: Boolean?,
    val limiter: Boolean?,
    val deviationPeakHz: String?,
    val pilotDeviationHz: String?,
    val rdsDeviationHz: String?,
    val mpxPowerDbr: String?,
    val rdsEnabled: Boolean?,
    val pi: String?,
    val ps: String?,
    val rt: String?,
    val pty: String?,
)

fun fmChannelsOf(data: JSONObject): List<FmChannel> = data.optJSONArray("channels").map {
    val quality = it.optString("quality")
    val all = Snapshot(quality in WITH_VALUE, it)
    val input = all.part("input")
    val processing = all.part("processing")
    val mpx = all.part("mpx")
    val rds = all.part("rds")
    FmChannel(
        it.optInt("channel"), quality, it.optString("origin") != REAL, all.number("frequency_hz"), all.flag("on_air"),
        input.text("source"), input.text("level_left_dbfs"), input.text("level_right_dbfs"), processing.text("preemphasis_us"),
        processing.flag("stereo"), processing.flag("limiter"), mpx.text("deviation_peak_hz"), mpx.text("pilot_deviation_hz"),
        mpx.text("rds_deviation_hz"), mpx.text("power_dbr"), rds.flag("enabled"), rds.text("pi"), rds.text("ps"), rds.text("rt"), rds.text("pty"),
    )
}

data class DabService(val label: String, val bitrateKbps: String?, val levelLeft: String?, val levelRight: String?, val liveId: String? = null)

data class DabChannel(
    val channel: Int,
    val quality: String,
    val simulated: Boolean,
    val block: String?,
    val frequencyHz: Long?,
    val onAir: Boolean?,
    val ensemble: String?,
    val eid: String?,
    val usedCu: String?,
    val totalCu: String?,
    val services: List<DabService>,
    val ficCrcErrors: String?,
    val mscUncorrected: String?,
    val etiActive: Boolean?,
    val etiFrames: String?,
    val etiCrcErrors: String?,
    val etiLostFrames: String?,
    val ediActive: Boolean?,
    val ediDestination: String?,
    val ediPackets: String?,
    val ediLostPackets: String?,
    val tistPresent: Boolean?,
    val tistOffsetMs: String?,
)

fun dabChannelsOf(data: JSONObject): List<DabChannel> = data.optJSONArray("channels").map {
    val quality = it.optString("quality")
    val usable = quality in WITH_VALUE
    val all = Snapshot(usable, it)
    val bitrates = it.optJSONArray("subchannels").map { sub -> sub.optInt("id") to sub.textOrNull("bitrate_kbps") }.toMap()
    val channel = it.optInt("channel")
    val services = it.optJSONArray("services").map { service ->
        val audio = Snapshot(usable, service.optJSONObject("audio"))
        val first = service.optJSONArray("subchannel_ids")?.takeIf { ids -> ids.length() > 0 }?.optInt(0)
        DabService(
            service.optString("label"), if (usable) bitrates[first] else null, audio.text("level_left_dbfs"), audio.text("level_right_dbfs"),
            first?.let { id -> "chain:$channel:$id" },
        )
    }
    val ensemble = all.part("ensemble")
    val capacity = all.part("capacity")
    val eti = all.part("eti")
    val edi = all.part("edi")
    val tist = all.part("tist")
    DabChannel(
        it.optInt("channel"), quality, it.optString("origin") != REAL, all.text("block"), all.number("frequency_hz"), all.flag("on_air"),
        ensemble.text("label"), ensemble.text("eid"), capacity.text("used_cu"), capacity.text("total_cu"), services,
        all.part("fic").text("crc_errors"), all.part("msc").text("rs_uncorrected"), eti.flag("active"), eti.text("frames"),
        eti.text("crc_errors"), eti.text("lost_frames"), edi.flag("active"), edi.text("destination"), edi.text("packets"),
        edi.text("lost_packets"), tist.flag("present"), tist.text("offset_ms"),
    )
}

/** A frequency in MHz, without trailing zeros. */
fun megahertz(hz: Long): String = BigDecimal.valueOf(hz).movePointLeft(6).stripTrailingZeros().toPlainString() + " MHz"
