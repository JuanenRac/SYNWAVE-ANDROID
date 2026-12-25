// =============================================================================
// SYNWAVE - EditorsController.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Reads and changes RDS, the output level timetable and the EDI reception. No order is kept to be sent later.
package es.electrohobby3d.synwave

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import java.util.concurrent.Executor

class EditorsController(private val api: StationApi, private val work: Executor) {
    var rds by mutableStateOf<RdsDoc?>(null)
        private set
    var profile by mutableStateOf(RdsProfile.BASIC)
        private set
    var power by mutableStateOf<PowerDoc?>(null)
        private set
    var reception by mutableStateOf<Reception?>(null)
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set
    var detail by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var me by mutableStateOf<Me?>(null)
        private set

    private var access: Access? = null

    @Volatile
    private var epoch = 0

    fun may(permission: String): Boolean = access?.signedIn == true && me?.permissions?.contains(permission) == true

    @Synchronized
    fun use(next: Access?) {
        if (next == access) return
        access = next
        epoch++
        rds = null
        power = null
        reception = null
        me = null
        notice = null
        detail = ""
        busy = false
        profile = RdsProfile.BASIC
    }

    private fun read(route: String, keep: (Envelope) -> Unit) {
        val at: Access
        val mine: Int
        synchronized(this) {
            at = access ?: return
            mine = epoch
        }
        work.execute {
            if (me == null) {
                val who = runCatching { api.read(at.target, at.bearer, "/api/v1/me") }.getOrNull()
                synchronized(this) { if (mine == epoch && who is Answered.Ok) me = meOf(who.value.data) }
            }
            val answered = runCatching { api.read(at.target, at.bearer, route) }.getOrNull()
            synchronized(this) {
                if (mine != epoch) return@execute
                if (answered is Answered.Ok) keep(answered.value) else failed(answered)
            }
        }
    }

    fun refreshRds() {
        read("/api/v1/preferences") { rdsProfileOf(it.data)?.let { kept -> profile = kept } }
        read("/api/v1/rds") { rds = rdsDocOf(it.data) }
    }

    fun refreshPower() = read("/api/power/timetable") { power = powerDocOf(it.data) }

    fun refreshReception() = read("/api/reception") { reception = receptionOf(it.data) }

    private fun order(send: (Access, String) -> Answered<Envelope>, after: () -> Unit) {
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
                if (answered is Answered.Ok) notice = Notice.DONE else failed(answered)
            }
            after()
        }
    }

    /** Kept for this visit even when the server has no preferences. */
    fun choose(next: RdsProfile) {
        profile = next
        val at = access ?: return
        val actor = me?.actor ?: return
        work.execute { runCatching { api.send(at.target, at.bearer, actor, rdsProfileCommand(next)) } }
    }

    fun saveRds(revision: Long, settings: org.json.JSONObject) {
        if (!may(CONFIGURE) || rdsProblem(settings) != null) return
        order({ at, actor -> api.send(at.target, at.bearer, actor, rdsCommand(revision, settings)) }, ::refreshRds)
    }

    fun savePower(doc: PowerDoc, plan: PowerPlan) {
        if (!may(CONFIGURE)) return
        order({ at, _ -> api.station(at.target, at.bearer, "/api/power/timetable", powerBody(doc, plan)) }, ::refreshPower)
    }

    fun switchReception(body: String) {
        if (!may(CONFIGURE) && !may(ADMINISTER)) return
        order({ at, _ -> api.station(at.target, at.bearer, "/api/reception/switch", body) }, ::refreshReception)
    }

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
