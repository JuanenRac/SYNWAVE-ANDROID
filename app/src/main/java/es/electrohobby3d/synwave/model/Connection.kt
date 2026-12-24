// =============================================================================
// SYNWAVE - Connection.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.*
import es.electrohobby3d.synwave.network.*

enum class Connection { NOT_CONFIGURED, CONNECTING, CONNECTED, STALE, NOT_CONNECTED }

/** Why the last attempt did not get an answer. */
enum class Failure { UNREACHABLE, CERTIFICATE, NOT_SYNWAVE, NO_WIFI, DOWNGRADE }

/** A critical order is sent only over a live connection; it is never kept to be sent later. */
fun canSendCritical(connection: Connection): Boolean = connection == Connection.CONNECTED

/** An answer older than this is no longer the current state. */
const val STALE_AFTER_MS = 10_000L

/** What the screen shows. [path], [version] and [ageMs] belong to the last answer and may be old: [connection] says so. */
data class LinkView(
    val connection: Connection,
    val path: Path? = null,
    val version: String? = null,
    val ageMs: Long? = null,
    val failure: Failure? = null,
    /** Unlike the fields above it is never an old value: anything but a live connection is UNKNOWN. */
    val mute: Mute = Mute.UNKNOWN,
)

/**
 * The state of the link, from the answers and failures of the attempts. Times are of a monotonic clock.
 * A result of an attempt started before the last [reset] is dropped: it belongs to other settings.
 */
class LinkTracker {
    private var generation = 0
    private var answer: Answer? = null
    private var answeredAt = 0L
    private var failure: Failure? = null

    @Synchronized
    fun reset() {
        generation++
        answer = null
        failure = null
    }

    /** The ticket to give back with the result of an attempt. */
    @Synchronized
    fun begin(): Int = generation

    @Synchronized
    fun succeeded(ticket: Int, result: Answer, now: Long) {
        if (ticket != generation) return
        answer = result
        answeredAt = now
        failure = null
    }

    @Synchronized
    fun failed(ticket: Int, reason: Failure) {
        if (ticket == generation) failure = reason
    }

    @Synchronized
    fun view(configured: Boolean, now: Long): LinkView {
        if (!configured) return LinkView(Connection.NOT_CONFIGURED)
        val last = answer
        val age = last?.let { (now - answeredAt).coerceAtLeast(0) }
        val connection = when {
            failure != null -> Connection.NOT_CONNECTED
            age == null -> Connection.CONNECTING
            age > STALE_AFTER_MS -> Connection.STALE
            else -> Connection.CONNECTED
        }
        val mute = if (connection == Connection.CONNECTED && last != null) last.mute else Mute.UNKNOWN
        return LinkView(connection, last?.path, last?.version, age, failure, mute)
    }
}
