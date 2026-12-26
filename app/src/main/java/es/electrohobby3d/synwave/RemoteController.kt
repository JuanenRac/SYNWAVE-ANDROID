// =============================================================================
// SYNWAVE - RemoteController.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// What the pages that read the server and send it one order at a time have in common. No order is kept to be sent later.
package es.electrohobby3d.synwave

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import java.util.concurrent.Executor

abstract class RemoteController(protected val api: StationApi, protected val work: Executor) {
    var notice by mutableStateOf<Notice?>(null)
        private set
    var detail by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var me by mutableStateOf<Me?>(null)
        private set

    protected var access: Access? = null
        private set

    @Volatile
    protected var epoch = 0
        private set

    fun may(permission: String): Boolean = access?.signedIn == true && me?.permissions?.contains(permission) == true

    val administrator: Boolean get() = access?.signedIn == true && me?.role == ADMINISTRATOR

    @Synchronized
    fun use(next: Access?) {
        if (next == access) return
        access = next
        epoch++
        me = null
        notice = null
        detail = ""
        busy = false
        forget()
    }

    /** Drops what was read: it belongs to another server or account. */
    protected abstract fun forget()

    private fun knowWho(at: Access, mine: Int) {
        if (me != null) return
        val who = runCatching { api.read(at.target, at.bearer, "/api/v1/me") }.getOrNull()
        synchronized(this) { if (mine == epoch && who is Answered.Ok) me = meOf(who.value.data) }
    }

    /** With [quiet] a route the server does not have, or does not give this role, leaves its part out without a word. */
    protected fun read(route: String, quiet: Boolean = false, lost: () -> Unit = {}, keep: (Envelope) -> Unit) {
        val at: Access
        val mine: Int
        synchronized(this) {
            at = access ?: return
            mine = epoch
        }
        work.execute {
            knowWho(at, mine)
            val answered = runCatching { api.read(at.target, at.bearer, route) }.getOrNull()
            synchronized(this) {
                if (mine != epoch) return@execute
                if (answered is Answered.Ok) {
                    // What could not be reached has answered: that notice is no longer true.
                    if (notice == Notice.UNREACHABLE) notice = null
                    keep(answered.value)
                } else {
                    lost()
                    if (!quiet || answered !is Answered.Refused && answered != Answered.Forbidden) failed(answered)
                }
            }
        }
    }

    protected fun order(send: (Access, String) -> Answered<Envelope>, keep: (Envelope) -> Unit, after: () -> Unit) {
        val at: Access
        val mine: Int
        val actor: String
        synchronized(this) {
            at = access ?: return
            actor = me?.actor ?: return
            if (!at.signedIn || busy) return
            busy = true
            notice = null
            mine = epoch
        }
        work.execute {
            val answered = runCatching { send(at, actor) }.getOrNull()
            synchronized(this) {
                if (mine != epoch) return@execute
                busy = false
                if (answered is Answered.Ok) {
                    notice = Notice.DONE
                    keep(answered.value)
                } else {
                    failed(answered)
                }
            }
            after()
        }
    }

    protected fun order(send: (Access, String) -> Answered<Envelope>, after: () -> Unit) = order(send, {}, after)

    private fun failed(answered: Answered<*>?) {
        detail = (answered as? Answered.Refused)?.reason.orEmpty()
        notice = when (answered) {
            Answered.Expired -> Notice.EXPIRED
            Answered.Forbidden -> Notice.FORBIDDEN
            is Answered.Refused -> if (answered.reason == "NOT_FOUND") Notice.NOT_OFFERED else Notice.REFUSED
            is Answered.None -> if (answered.reason == Lost.CERTIFICATE) Notice.CERTIFICATE else Notice.UNREACHABLE
            else -> Notice.UNEXPECTED
        }
    }
}
