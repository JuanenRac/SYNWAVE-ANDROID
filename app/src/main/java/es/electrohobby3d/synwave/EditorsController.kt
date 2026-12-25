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

class EditorsController(api: StationApi, work: Executor) : RemoteController(api, work) {
    var rds by mutableStateOf<RdsDoc?>(null)
        private set
    var profile by mutableStateOf(RdsProfile.BASIC)
        private set
    var power by mutableStateOf<PowerDoc?>(null)
        private set
    var reception by mutableStateOf<Reception?>(null)
        private set

    override fun forget() {
        rds = null
        power = null
        reception = null
        profile = RdsProfile.BASIC
    }

    fun refreshRds() {
        read("/api/v1/preferences") { rdsProfileOf(it.data)?.let { kept -> profile = kept } }
        read("/api/v1/rds") { rds = rdsDocOf(it.data) }
    }

    fun refreshPower() = read("/api/power/timetable") { power = powerDocOf(it.data) }

    fun refreshReception() = read("/api/reception") { reception = receptionOf(it.data) }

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

    /** The licensed limit of the output level; an empty [typed] takes it away. */
    fun saveLimit(revision: Long, typed: String) {
        if (!may(LEVEL_CEILING)) return
        val body = limitBody(revision, typed) ?: return
        order({ at, _ -> api.station(at.target, at.bearer, "/api/power/limit", body) }, ::refreshPower)
    }
}
