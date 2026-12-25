// =============================================================================
// SYNWAVE - StationModel.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// What SYNWAVE-SERVER says about the station, and the orders the application builds. Nothing here talks to the network.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONArray
import org.json.JSONObject

/** The permissions of the server, as GET /api/v1/me names them. */
const val READ = "read"
const val ACKNOWLEDGE = "acknowledge"
const val CONFIGURE = "configure"
const val ADMINISTER = "administer"
const val ADMINISTRATOR = "administrator"
const val INHIBIT = "inhibit"
const val CLEAR_FAULT = "clear_fault"
const val AUDIT = "audit"
const val PROGRAMME = "programme"
const val ARM = "arm"
const val TRANSMIT = "transmit"

/** The role that reads the audit and nothing else: the transmitter and every other route are closed to it. */
const val AUDITOR = "auditor"

/** The conditions to transmit, in the order of the contract; the server sends those not met. */
val TX_CONDITIONS = listOf(
    "TX_REQUEST", "SYSTEM_READY", "CONFIG_VALID", "SIGNAL_READY", "FPGA_READY", "DAC_READY", "CLOCKS_VALID", "REFERENCE_OK", "PA_READY",
    "COOLING_OK", "RF_PATH_VALID", "WATCHDOG_OK", "INTERLOCK_OK", "NO_LATCHED_FAULT",
)

val ANNOUNCEMENTS = listOf(
    "road_traffic", "transport", "warning", "news", "weather", "event", "special_event", "programme_information", "sport", "financial",
)

/** The programme fields with a text, and how long each may be. */
val TEXT_LIMITS = linkedMapOf("service_label" to 16, "short_label" to 8, "radiotext" to 64, "dls" to 128, "audio_source" to 32)

/** The programme as the screen groups it. */
val AUDIO_FIELDS = listOf("audio_source", "announcements")
val DAB_FIELDS = listOf("service_label", "short_label", "dls")
val RDS_FIELDS = listOf("radiotext")

internal fun JSONObject.textOrNull(name: String): String? = if (isNull(name)) null else optString(name).ifEmpty { null }

internal fun JSONObject.longOrNull(name: String): Long? = if (isNull(name) || !has(name)) null else optLong(name)

internal fun <T> JSONArray?.map(read: (JSONObject) -> T): List<T> =
    (0 until (this?.length() ?: 0)).mapNotNull { this?.optJSONObject(it) }.map(read)

private fun JSONArray?.strings(): List<String> = (0 until (this?.length() ?: 0)).map { this?.optString(it).orEmpty() }

data class Me(val actor: String, val role: String, val permissions: Set<String>)

fun meOf(data: JSONObject): Me = Me(data.optString("actor"), data.optString("role"), data.optJSONArray("permissions").strings().toSet())

/** The transmitter as last read. [rfCondition] and the rest are only shown while the reading is fresh. */
data class StationState(
    val health: String,
    val state: String,
    val rfCondition: String,
    val blockers: List<String>,
    val generation: Long,
    val simulated: Boolean,
    val mute: Mute,
    val reference: String?,
    val localOnly: String?,
    val canonical: String = "",
    /** The server counts the time without a time reference. */
    val referenceLost: Boolean = false,
    /** When the reference was lost, and the seconds left without it; null when the server does not say. */
    val lostAt: String = "",
    val holdoverFm: Long? = null,
    val holdoverDab: Long? = null,
)

/** A confirmation of the mute is not repeated against the RF condition. */
fun muteOf(transmitter: JSONObject): Mute = when {
    !transmitter.has("mute_request") -> Mute.NO_REPORT
    else -> when (transmitter.optJSONObject("mute_request")?.optString("status")) {
        "REQUESTED" -> Mute.REQUESTED
        "CONFIRMED" -> if (transmitter.optString("rf_condition") in setOf("MUTED", "FAULT-MUTED")) Mute.CONFIRMED else Mute.UNCONFIRMED
        "UNCONFIRMED" -> Mute.UNCONFIRMED
        else -> Mute.UNKNOWN
    }
}

fun stationOf(data: JSONObject): StationState {
    val transmitter = data.optJSONObject("transmitter") ?: JSONObject()
    val reference = transmitter.optJSONObject("reference")
    val lock = transmitter.optJSONObject("local_only")
    return StationState(
        health = data.optString("health", "UNKNOWN"),
        state = transmitter.optString("state"),
        canonical = transmitter.optString("canonical_state"),
        rfCondition = transmitter.optString("rf_condition", "UNKNOWN"),
        blockers = transmitter.optJSONArray("blockers").strings(),
        generation = data.optLong("config_generation"),
        simulated = data.optBoolean("simulated"),
        mute = muteOf(transmitter),
        reference = reference?.let { it.textOrNull("source") ?: "UNKNOWN" },
        referenceLost = reference?.textOrNull("lost_at") != null,
        lostAt = reference?.textOrNull("lost_at").orEmpty(),
        holdoverFm = reference?.optJSONObject("remaining_s")?.longOrNull("fm"),
        holdoverDab = reference?.optJSONObject("remaining_s")?.longOrNull("dab"),
        // A lock that cannot be read is taken as set.
        localOnly = lock?.let { if (!it.optBoolean("readable")) "UNREADABLE" else if (it.optBoolean("locked")) "SET" else "OFF" },
    )
}

data class Alarm(
    val id: String,
    val code: String,
    val severity: String,
    val startedAt: String,
    val active: Boolean,
    val latched: Boolean,
    val acknowledgedBy: String?,
    /** For a closed alarm, when it was closed. */
    val updatedAt: String = "",
)

private val SEVERITY_RANK = listOf("INFO", "WARNING", "ERROR", "CRITICAL")

/** Active alarms first, the most severe and newest at the top; then the closed ones. */
fun alarmsOf(data: JSONObject): List<Alarm> = data.optJSONArray("alarms").map {
    Alarm(
        it.optString("alarm_id"), it.optString("code"), it.optString("severity"), it.optString("started_at"),
        it.optBoolean("active"), it.optBoolean("latched"), it.textOrNull("acknowledged_by"), it.optString("updated_at"),
    )
}.sortedWith(
    compareByDescending<Alarm> { it.active }.thenByDescending { SEVERITY_RANK.indexOf(it.severity) }.thenByDescending { it.startedAt },
)

data class Event(val sequence: Long, val time: String, val severity: String, val type: String)

fun eventsOf(data: JSONObject): List<Event> = data.optJSONArray("events").map {
    Event(it.optLong("sequence"), it.optString("timestamp_utc"), it.optString("severity"), it.optString("event_type"))
}.sortedByDescending { it.sequence }.take(50)

/** The programme fields that are set, each as text; the announcements are a list of names. */
data class Fields(val texts: Map<String, String> = emptyMap(), val announcements: List<String> = emptyList()) {
    val isEmpty: Boolean get() = texts.isEmpty() && announcements.isEmpty()

    /** An absent field is left to the timetable, so nothing empty is sent. */
    fun toJson(): JSONObject {
        val out = JSONObject()
        texts.forEach { (name, value) -> if (value.isNotEmpty()) out.put(name, value) }
        if (announcements.isNotEmpty()) out.put("announcements", JSONArray(ANNOUNCEMENTS.filter { it in announcements }))
        return out
    }
}

fun fieldsOf(data: JSONObject?): Fields = Fields(
    TEXT_LIMITS.keys.mapNotNull { name -> data?.textOrNull(name)?.let { name to it } }.toMap(),
    data?.optJSONArray("announcements").strings(),
)

data class ManualOverride(val actor: String, val until: String?)

data class Programme(
    val zone: String,
    val localNow: String,
    val inForce: Fields,
    val override: ManualOverride?,
    val nextAt: String?,
    val next: Fields,
)

fun programmeOf(data: JSONObject): Programme {
    val next = data.optJSONObject("next")
    return Programme(
        zone = data.optString("time_zone"),
        localNow = data.optString("now_local").replace('T', ' '),
        inForce = fieldsOf(data.optJSONObject("programme")),
        override = data.optJSONObject("override")?.let { ManualOverride(it.optString("actor"), it.textOrNull("until")) },
        nextAt = next?.textOrNull("local")?.replace('T', ' '),
        next = fieldsOf(next?.optJSONObject("programme")),
    )
}

data class Change(val local: String, val fields: Fields)

fun previewOf(data: JSONObject): List<Change> = data.optJSONArray("changes").map {
    Change(it.optString("local").replace('T', ' '), fieldsOf(it.optJSONObject("programme")))
}

/** A weekly entry ([days] not empty), a one-off event, or with [DEFAULTS] the defaults and the time zone. */
data class Entry(
    val kind: String,
    val id: String,
    val name: String = "",
    val days: List<Int> = emptyList(),
    val start: String = "",
    val end: String = "",
    val fields: Fields = Fields(),
    val zone: String = "",
)

const val WEEKLY = "weekly"
const val EVENTS = "events"
const val DEFAULTS = "defaults"
const val ENTRIES_MAX = 100

/** The timetable exactly as the server holds it, so that an edit sends back everything it does not touch. */
data class Timetable(val revision: Long, val json: String) {
    private fun table(): JSONObject = JSONObject(json)

    fun entries(kind: String): List<Entry> = table().optJSONArray(kind).map {
        val days = it.optJSONArray("days")
        Entry(
            kind, it.optString("id"), it.optString("name"), (0 until (days?.length() ?: 0)).map { index -> days!!.optInt(index) },
            it.optString("start"), it.optString("end"), fieldsOf(it.optJSONObject("changes")),
        )
    }

    fun defaults(): Entry = table().let { Entry(DEFAULTS, DEFAULTS, fields = fieldsOf(it.optJSONObject("defaults")), zone = it.optString("time_zone")) }

    /** The whole timetable with [entry] put in place of the one of its identifier, added, or with [remove] taken out. */
    fun with(entry: Entry, remove: Boolean = false): JSONObject {
        val table = table()
        if (entry.kind == DEFAULTS) return table.put("time_zone", entry.zone.trim()).put("defaults", entry.fields.toJson())
        val old = table.optJSONArray(entry.kind) ?: JSONArray()
        val made = JSONObject().put("id", entry.id).put("name", entry.name.trim()).put("start", entry.start.trim())
            .put("end", entry.end.trim()).put("changes", entry.fields.toJson())
        if (entry.kind == WEEKLY) made.put("days", JSONArray(entry.days.sorted()))
        val out = JSONArray()
        var found = false
        for (index in 0 until old.length()) {
            val item = old.getJSONObject(index)
            if (item.optString("id") != entry.id) out.put(item) else {
                found = true
                if (!remove) out.put(made)
            }
        }
        if (!found && !remove) out.put(made)
        return table.put(entry.kind, out)
    }
}

fun timetableOf(data: JSONObject): Timetable = Timetable(data.optLong("revision"), (data.optJSONObject("timetable") ?: JSONObject()).toString())

private val CLOCK = Regex("([01]\\d|2[0-3]):[0-5]\\d")
private val LOCAL_TIME = Regex("\\d{4}-\\d{2}-\\d{2}T([01]\\d|2[0-3]):[0-5]\\d")

/** What can be told before sending; the server judges the rest, the overlaps among it. */
fun isComplete(entry: Entry): Boolean = when (entry.kind) {
    WEEKLY -> entry.name.isNotBlank() && entry.days.isNotEmpty() && CLOCK.matches(entry.start.trim()) &&
        (CLOCK.matches(entry.end.trim()) || entry.end.trim() == "24:00")
    EVENTS -> entry.name.isNotBlank() && LOCAL_TIME.matches(entry.start.trim()) && LOCAL_TIME.matches(entry.end.trim())
    else -> entry.zone.isNotBlank()
}

data class Transaction(val id: String, val state: String, val baseGeneration: Long, val targetGeneration: Long, val report: List<Pair<String, String>>)

fun transactionOf(data: JSONObject): Transaction = Transaction(
    data.optString("txn_id"), data.optString("state"), data.optLong("base_generation"), data.optLong("target_generation"),
    data.optJSONArray("report").map { it.optString("rule") to it.optString("result") },
)

/** The steps the server accepts from each state; a commit also has its guards, which only the server can judge. */
fun stepsFor(state: String): List<String> = when (state) {
    "CREATED" -> listOf("stage", "abort")
    "STAGED" -> listOf("validate", "abort")
    "VALIDATED" -> listOf("prepare", "abort")
    "PREPARED" -> listOf("commit", "abort")
    else -> emptyList()
}

enum class SettingType { NUMBER, TEXT, BOOLEAN }

data class SettingRow(val name: String = "", val type: SettingType = SettingType.NUMBER, val value: String = "")

const val SETTINGS_MAX = 64
private val SETTING_NAME = Regex("[a-z][a-z0-9_.]{0,63}")

/** The settings of the rows, or null when a name or a value is not accepted by the server. */
fun settingsFrom(rows: List<SettingRow>): JSONObject? {
    if (rows.isEmpty() || rows.size > SETTINGS_MAX) return null
    val out = JSONObject()
    for (row in rows) {
        if (!SETTING_NAME.matches(row.name) || out.has(row.name)) return null
        when (row.type) {
            SettingType.NUMBER -> {
                val number = row.value.trim().toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
                val whole = row.value.trim().toLongOrNull()
                if (whole != null) out.put(row.name, whole) else out.put(row.name, number)
            }
            SettingType.BOOLEAN -> out.put(row.name, row.value.toBooleanStrictOrNull() ?: return null)
            SettingType.TEXT -> out.put(row.name, row.value.takeIf { it.length <= 256 } ?: return null)
        }
    }
    return out
}

fun currentSettingsOf(data: JSONObject): Map<String, String> {
    val settings = data.optJSONObject("settings") ?: return emptyMap()
    return settings.keys().asSequence().sorted().associateWith { settings.opt(it).toString() }
}

data class SystemInfo(
    val version: String,
    val health: String,
    val activeAlarms: Int,
    val criticalAlarms: Int,
    val platform: String,
    val uptimeSeconds: Long,
    val freeMemory: Long,
    val totalMemory: Long,
    val freeDisk: Long?,
    val mqttConnected: Boolean?,
    val restartAvailable: Boolean,
)

fun systemInfoOf(data: JSONObject): SystemInfo {
    val memory = data.optJSONObject("memory")
    val disk = data.optJSONObject("data")?.optJSONObject("disk")
    val mqtt = data.optJSONObject("mqtt")
    return SystemInfo(
        data.optString("version"), data.optString("health"), data.optInt("active_alarms"), data.optInt("critical_alarms"),
        (data.optString("platform") + " " + data.optString("arch")).trim(), data.optLong("uptime_s"),
        memory?.optLong("free_bytes") ?: 0, memory?.optLong("total_bytes") ?: 0, disk?.longOrNull("free_bytes"),
        mqtt?.takeIf { it.optBoolean("configured") }?.optBoolean("connected"), data.optBoolean("restart_available"),
    )
}

fun linesOf(data: JSONObject): List<String> = data.optJSONArray("entries").map {
    "${it.optString("timestamp_utc")} ${it.optString("level").uppercase()} ${it.optString("message")}"
}

fun auditOf(data: JSONObject): List<String> = data.optJSONArray("entries").map {
    "${it.optString("timestamp_utc")} ${it.optString("actor")} ${it.optString("action")} ${it.optString("target")} ${it.optString("outcome")}"
}

/** Where the hash chain of the audit breaks; [brokenAt] counts lines from 0. */
data class AuditCheck(val intact: Boolean, val entries: Int, val unsealed: Int, val brokenAt: Int?)

/** An answer that does not say the chain is intact is not taken as intact. */
fun auditCheckOf(data: JSONObject): AuditCheck = AuditCheck(
    data.optBoolean("intact"), data.optInt("entries"), data.optInt("unsealed"), if (data.isNull("broken_at")) null else data.optInt("broken_at"),
)

/** The short reason of a refusal: the code, the reason and what holds it back, as far as the server said. */
fun refusalOf(body: String): String {
    val error = runCatching { JSONObject(body) }.getOrNull()?.optJSONObject("error") ?: return ""
    val details = error.optJSONObject("details")
    val problems = details?.optJSONArray("problems").map {
        listOfNotNull(it.textOrNull("entry"), it.textOrNull("other"), it.textOrNull("field"), it.textOrNull("problem")).joinToString(" ")
    }
    val more = listOfNotNull(details?.textOrNull("reason")) + details?.optJSONArray("blockers").strings() + problems
    return (listOf(error.optString("code")) + more).filter { it.isNotEmpty() }.joinToString(", ")
}

/** Only once a person confirmed it: a new period without the time reference, FM only. It arms and starts nothing. */
fun renewHoldoverCommand() =
    Command("/api/v1/clock/holdover/renew", "holdover.renew", "clock", JSONObject().put("confirm", true))
