// =============================================================================
// SYNWAVE - Handoff.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.util.concurrent.Executor

// Handing the session over to the watch through the Data Layer of Wear OS. The password never travels: only the address,
// the certificate fingerprint and the session token, and only after the person has confirmed it on the phone.

const val HANDOFF_PATH = "/synwave/session"
const val REVOKE_PATH = "/synwave/session-revoked"
const val REVOKE_AT = "at"
const val WATCH_CAPABILITY = "synwave_watch"
const val HANDOFF_KEPT: Byte = 1

data class Watch(val id: String, val name: String)

/** What the phone asks of the Data Layer. Its calls block. */
interface WatchGateway {
    /** The watches with the application within reach; null when this phone has no Data Layer. */
    fun watches(): List<Watch>?

    /** True only when the watch answers that it has kept the session. */
    fun send(watch: Watch, message: ByteArray): Boolean

    /** Tells every watch, also one that is away now, to erase what was handed over up to [at]. Carries no secret. */
    fun revoke(at: Long)
}

/** The message for the watch; null when it cannot be sent safely, which is the case without a certificate fingerprint. */
fun handoffMessage(session: Session, issued: Long): ByteArray? {
    val pin = session.target.pin ?: return null
    if (session.token.length !in 1..512 || session.token.any { it !in '!'..'~' }) return null
    return JSONObject().put("v", 1).put("address", session.target.base).put("fingerprint", pin)
        .put("token", session.token).put("issued", issued).toString().toByteArray(Charsets.UTF_8)
}

enum class Handover { IDLE, LOOKING, CONFIRM, SENDING, SENT, NO_WATCH, UNAVAILABLE, FAILED }

/** One handover at a time. Nothing is sent before [confirm], and ending the session makes the watch erase it. */
class HandoffController(private val gateway: WatchGateway, private val work: Executor, private val clock: () -> Long) {
    var state by mutableStateOf(Handover.IDLE)
        private set

    /** The watches the confirmation names. */
    var watches by mutableStateOf<List<Watch>>(emptyList())
        private set

    private var offered: Session? = null
    private var epoch = 0

    @Synchronized
    fun look(session: Session) {
        if (state == Handover.LOOKING || state == Handover.SENDING || session.target.pin == null) return
        state = Handover.LOOKING
        offered = session
        val mine = epoch
        work.execute {
            val found = runCatching { gateway.watches() }.getOrNull()
            synchronized(this) {
                if (mine != epoch) return@execute
                watches = found.orEmpty()
                state = when {
                    found == null -> Handover.UNAVAILABLE
                    found.isEmpty() -> Handover.NO_WATCH
                    else -> Handover.CONFIRM
                }
            }
        }
    }

    /** The person said yes. [current] has to be the very session the question was about. */
    @Synchronized
    fun confirm(current: Session?) {
        val session = offered
        if (state != Handover.CONFIRM || session == null || session !== current) return cancel()
        val message = handoffMessage(session, clock()) ?: return cancel()
        val chosen = watches
        state = Handover.SENDING
        val mine = epoch
        work.execute {
            // Signed out while waiting for its turn: nothing leaves the phone.
            if (synchronized(this) { mine != epoch }) return@execute
            val kept = chosen.count { runCatching { gateway.send(it, message) }.getOrDefault(false) }
            synchronized(this) {
                if (mine != epoch) return@execute
                state = if (kept == chosen.size) Handover.SENT else Handover.FAILED
            }
        }
    }

    @Synchronized
    fun cancel() {
        offered = null
        watches = emptyList()
        state = Handover.IDLE
    }

    /** The session of the phone is over: whatever a watch was given goes too. */
    @Synchronized
    fun ended() {
        epoch++
        cancel()
        val at = clock()
        // The same single thread as the sending, so this always comes after a message already on its way.
        work.execute { runCatching { gateway.revoke(at) } }
    }
}
