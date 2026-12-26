// =============================================================================
// SYNWAVE - EquipmentController.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Continuity, the recorder and the black box, and what each role may do. The only orders are a mark of the recorder and
// keeping a capture, both off on the phone until the person switches them on. No order is kept to be sent later.
package es.electrohobby3d.synwave

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import java.net.URLEncoder
import java.util.concurrent.Executor

private const val HOUR_MS = 3_600_000L

private fun segment(value: String): String = URLEncoder.encode(value, "UTF-8")

class EquipmentController(api: StationApi, work: Executor, private val now: () -> Long = System::currentTimeMillis) : RemoteController(api, work) {
    /** The switches of this phone; a change that is off is not sent. */
    var allows: (Feature) -> Boolean = { false }

    /** What the factory fixed the unit for; null while unknown, and then everything is shown. */
    var profile by mutableStateOf<UnitProfile?>(null)
        private set
    var continuity by mutableStateOf<Continuity?>(null)
        private set
    var recorder by mutableStateOf<Recorder?>(null)
        private set
    var blackBox by mutableStateOf<BlackBox?>(null)
        private set
    var segments by mutableStateOf<Segments?>(null)
        private set
    var marks by mutableStateOf<List<RecorderMark>>(emptyList())
        private set
    var roles by mutableStateOf<Roles?>(null)
        private set

    /** The period and the stream of the list of files; [spanFrom] and [spanTo] are those of what is held. */
    var hours by mutableStateOf(6)
        private set
    var stream by mutableStateOf("")
        private set
    var spanFrom by mutableStateOf(0L)
        private set
    var spanTo by mutableStateOf(0L)
        private set

    override fun forget() {
        profile = null
        continuity = null
        recorder = null
        blackBox = null
        segments = null
        marks = emptyList()
        roles = null
    }

    /** What was read stays when a later reading fails. */
    fun refreshProfile() = read("/api/v1/equipment", quiet = true) { profile = unitProfileOf(it.data) }

    fun refreshContinuity() = read("/api/continuity", lost = { continuity = null }) { continuity = continuityOf(it.data) }

    fun refreshRecorder() {
        read("/api/recorder", lost = { recorder = null }) { recorder = recorderOf(it.data) }
        read("/api/blackbox", lost = { blackBox = null }) { blackBox = blackBoxOf(it.data) }
    }

    fun refreshFiles(hours: Int = this.hours, stream: String = this.stream) {
        this.hours = hours
        this.stream = stream
        val to = now()
        val from = to - hours * HOUR_MS
        val which = if (stream.isEmpty()) "" else "&stream=${segment(stream)}"
        read("/api/recorder/list?from_ms=$from&to_ms=$to$which", lost = { segments = null }) {
            segments = segmentsOf(it.data)
            spanFrom = from
            spanTo = to
        }
        read("/api/recorder/marks?from_ms=$from&to_ms=$to", lost = { marks = emptyList() }) { marks = marksOf(it.data) }
    }

    /** The following page of the list of files. */
    fun moreFiles() {
        val held = segments ?: return
        val next = held.next ?: return
        val which = if (stream.isEmpty()) "" else "&stream=${segment(stream)}"
        read("/api/recorder/list?from_ms=$next&to_ms=$spanTo$which") {
            val more = segmentsOf(it.data)
            val seen = held.items.map { item -> item.file }.toSet()
            segments = Segments(held.items + more.items.filter { item -> item.file !in seen }, more.next)
        }
    }

    fun refreshRoles() = read("/api/admin/roles", lost = { roles = null }) { roles = rolesOf(it.data) }

    fun mayMark(): Boolean = allows(Feature.RECORDER_MARK) && may(ACKNOWLEDGE)

    fun mayKeep(): Boolean = allows(Feature.BLACKBOX_KEEP) && may(ACKNOWLEDGE)

    fun addMark(text: String) {
        if (!mayMark() || recorder?.link != "ok") return
        val body = markBody(text, now()) ?: return
        order({ at, _ -> api.station(at.target, at.bearer, "/api/recorder/mark", body) }, { refreshFiles() })
    }

    fun keepCapture(id: String, keep: Boolean) {
        if (!mayKeep() || blackBox?.captures?.any { it.id == id } != true) return
        order({ at, _ -> api.station(at.target, at.bearer, "/api/blackbox/${segment(id)}/keep", keepBody(keep)) }, ::refreshRecorder)
    }
}
