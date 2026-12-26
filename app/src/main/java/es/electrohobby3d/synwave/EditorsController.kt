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
    var traffic by mutableStateOf<Traffic?>(null)
        private set
    var sources by mutableStateOf<RdsSources?>(null)
        private set

    override fun forget() {
        rds = null
        power = null
        reception = null
        traffic = null
        sources = null
        profile = RdsProfile.BASIC
        unkept = null
    }

    /** A choice the server has not taken: it stands for this visit. */
    private var unkept: RdsProfile? = null

    fun refreshRds() {
        read("/api/v1/preferences") { rdsProfileOf(it.data)?.let { kept -> profile = unkept ?: kept } }
        read("/api/v1/rds") {
            rds = rdsDocOf(it.data)
            traffic = trafficOf(it.data)
        }
        read("/api/rds/sources", quiet = true) { sources = rdsSourcesOf(it.data) }
    }

    /** A traffic announcement of the own station ([station] null) or of another network, for [minutes]. */
    fun startTraffic(station: String?, minutes: Int) {
        if (!may(PROGRAMME) || minutes !in 1..TRAFFIC_MINUTES_MAX || traffic?.carriers?.any { it.pi == station } != true) return
        order({ at, actor -> api.send(at.target, at.bearer, actor, trafficCommand(true, minutes, station)) }, ::refreshRds)
    }

    fun stopTraffic(station: String?) {
        if (!may(PROGRAMME) || traffic?.running?.any { it.station == station } != true) return
        order({ at, actor -> api.send(at.target, at.bearer, actor, trafficCommand(false, null, station)) }, ::refreshRds)
    }

    /** The sources go back as they came, with one of them switched. */
    fun switchSource(id: String, enabled: Boolean) {
        if (!may(CONFIGURE)) return
        val body = sources?.switched(id, enabled) ?: return
        order({ at, _ -> api.station(at.target, at.bearer, "/api/rds/sources", body) }, ::refreshRds)
    }

    fun refreshPower() = read("/api/power/timetable") { power = powerDocOf(it.data) }

    fun refreshReception() = read("/api/reception") { reception = receptionOf(it.data) }

    /** Kept for this visit even when the server has no preferences. */
    fun choose(next: RdsProfile) {
        profile = next
        unkept = next
        val at = access ?: return
        val actor = me?.actor ?: return
        // A server that does not take the choice says nothing to the person: it simply is not kept.
        work.execute {
            val answered = runCatching { api.send(at.target, at.bearer, actor, rdsProfileCommand(next)) }.getOrNull()
            synchronized(this) { if (answered is Answered.Ok && unkept == next) unkept = null }
        }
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
