// =============================================================================
// SYNWAVE - model/Visual.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// What the drawn parts of the screens take from the readings: how good a state is, how full a gauge and the values seen
// while a page is open. Nothing is made up: without a reading the state is idle and the gauge is empty.
package es.electrohobby3d.synwave.model

/** How a state is to be taken. A screen never tells it by colour alone: there is always an icon or the words. */
enum class Tone { GOOD, WARN, BAD, IDLE }

fun healthTone(code: String): Tone = when (code) {
    "ONLINE" -> Tone.GOOD
    "STARTING", "DEGRADED", "WARNING", "MAINTENANCE" -> Tone.WARN
    "ERROR", "CRITICAL", "OFFLINE" -> Tone.BAD
    else -> Tone.IDLE
}

/** Both the canonical states of the transmitter and the older ones. */
fun transmitterTone(code: String): Tone = when (code) {
    "TX_ACTIVE" -> Tone.GOOD
    "FAULT_MUTED", "FAULT_LATCHED", "RECOVERY_REQUIRED" -> Tone.BAD
    "STOPPED", "BOOT_SAFE", "DISARMED_READY", "" -> Tone.IDLE
    else -> Tone.WARN
}

fun rfTone(code: String): Tone = when (code) {
    "ACTIVE" -> Tone.GOOD
    "FAULT-MUTED" -> Tone.BAD
    else -> Tone.IDLE
}

fun severityTone(code: String): Tone = when (code.uppercase(java.util.Locale.ROOT)) {
    "WARNING" -> Tone.WARN
    "ERROR", "CRITICAL" -> Tone.BAD
    else -> Tone.IDLE
}

/** What feeds a station: main, backup, file, silence, external or off. */
fun sourceTone(source: String): Tone = when (source) {
    "main", "external" -> Tone.GOOD
    "backup", "file" -> Tone.WARN
    "silence" -> Tone.BAD
    else -> Tone.IDLE
}

/** The worst of several states; idle for none. */
fun worstOf(tones: List<Tone>): Tone = listOf(Tone.BAD, Tone.WARN, Tone.GOOD).firstOrNull { it in tones } ?: Tone.IDLE

/** The part of a whole, from 0 to 1; null when either is missing or the whole is not above zero. */
fun fractionOf(used: Double?, total: Double?): Float? {
    if (used == null || total == null || !used.isFinite() || !total.isFinite() || total <= 0.0) return null
    return (used / total).coerceIn(0.0, 1.0).toFloat()
}

/** The last values of some readings, kept while a page is open. A missing reading leaves a gap. */
class Trail(private val size: Int = 60) {
    private val values = HashMap<String, ArrayDeque<Double?>>()

    fun add(key: String, value: Double?) {
        val kept = values.getOrPut(key) { ArrayDeque() }
        kept.addLast(value?.takeIf { it.isFinite() })
        while (kept.size > size) kept.removeFirst()
    }

    fun of(key: String): List<Double?> = values[key]?.toList().orEmpty()
}
