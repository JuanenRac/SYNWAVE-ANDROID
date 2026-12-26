// =============================================================================
// SYNWAVE - AnalyzerController.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Reads the RF analyzer through the server while its page is on the screen, and retunes its receiver. Reception only.
package es.electrohobby3d.synwave

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import es.electrohobby3d.synwave.network.Target
import org.json.JSONObject
import java.util.concurrent.Executor

private const val WATERFALL = "/api/v1/analyzer/waterfall?rows=60&cols=200"

class AnalyzerController(private val api: StationApi, private val work: Executor) {
    var summary by mutableStateOf<AnalyzerSummary?>(null)
        private set
    var spectrum by mutableStateOf<Spectrum?>(null)
        private set
    var waterfall by mutableStateOf<List<List<Double>>>(emptyList())
        private set
    var fm by mutableStateOf<AnalyzerFm?>(null)
        private set
    var mask by mutableStateOf<MaskVerdict?>(null)
        private set
    var limits by mutableStateOf<List<LimitCheck>>(emptyList())
        private set
    var history by mutableStateOf<FmHistory?>(null)
        private set
    var campaigns by mutableStateOf<Campaigns?>(null)
        private set

    /** Why the last reading or order failed; null when it did not. */
    var notice by mutableStateOf<Notice?>(null)
        private set
    var detail by mutableStateOf("")
        private set

    private var access: Access? = null
    private var reading = false

    @Volatile
    private var epoch = 0

    /** Another server or account: what was read belongs to the old one. */
    @Synchronized
    fun use(next: Access?) {
        if (next == access) return
        access = next
        epoch++
        reading = false
        summary = null
        spectrum = null
        waterfall = emptyList()
        fm = null
        mask = null
        limits = emptyList()
        history = null
        campaigns = null
        notice = null
        detail = ""
    }

    /** One reading at a time; what does not arrive leaves the screen empty, never with old figures shown as new. */
    fun refresh() {
        val at: Access
        val mine: Int
        synchronized(this) {
            at = access ?: return
            if (reading) return
            reading = true
            mine = epoch
        }
        work.execute {
            val head = runCatching { api.read(at.target, at.bearer, "/api/v1/analyzer") }.getOrNull()
            val there = head is Answered.Ok && head.value.data.optString("link") == "ok"
            val drawn = if (there) runCatching { api.read(at.target, at.bearer, "/api/v1/analyzer/spectrum") }.getOrNull() else null
            val fallen = if (there) runCatching { api.read(at.target, at.bearer, WATERFALL) }.getOrNull() else null
            val heard = if (there) runCatching { api.read(at.target, at.bearer, "/api/v1/analyzer/fm") }.getOrNull() else null
            synchronized(this) {
                if (mine != epoch) return@execute
                reading = false
                fm = (heard as? Answered.Ok)?.let { analyzerFmOf(it.value.data) }
                summary = (head as? Answered.Ok)?.let { analyzerOf(it.value.data) }
                mask = if (there) (head as Answered.Ok).let { maskVerdictOf(it.value.data) } else null
                spectrum = (drawn as? Answered.Ok)?.let { spectrumOf(it.value.data) }
                waterfall = (fallen as? Answered.Ok)?.let { waterfallOf(it.value.data) }.orEmpty()
                if (head !is Answered.Ok) failed(head)
            }
        }
    }

    /** The verdicts the server keeps. A server without one of them leaves its part out without a word. */
    fun refreshVerdicts() {
        val at: Access
        val mine: Int
        synchronized(this) {
            at = access ?: return
            mine = epoch
        }
        work.execute {
            fun data(route: String): JSONObject? =
                (runCatching { api.read(at.target, at.bearer, route) }.getOrNull() as? Answered.Ok)?.value?.data
            val checks = data("/api/analyzer/alarms")
            val fmHistory = data("/api/analyzer/fm/history")
            val runs = data("/api/analyzer/campaigns")
            synchronized(this) {
                if (mine != epoch) return@execute
                limits = checks?.let { limitChecksOf(it) }.orEmpty()
                history = fmHistory?.let { fmHistoryOf(it) }
                campaigns = runs?.let { campaignsOf(it) }
            }
        }
    }

    /** Asks the receiver to listen elsewhere. Nothing here can make anything transmit. */
    fun tune(frequencyHz: Long, gainDb: Double?) {
        val at: Access
        val mine: Int
        synchronized(this) {
            at = access ?: return
            if (!at.signedIn) return
            mine = epoch
            notice = null
        }
        val body = JSONObject().put("frequency_hz", frequencyHz)
        if (gainDb != null) body.put("gain_db", gainDb)
        work.execute {
            val answered = runCatching { api.tune(at.target, at.bearer, body.toString()) }.getOrNull()
            synchronized(this) {
                if (mine != epoch) return@execute
                if (answered is Answered.Ok) notice = Notice.DONE else failed(answered)
            }
        }
    }

    private fun failed(answered: Answered<*>?) {
        detail = (answered as? Answered.Refused)?.reason.orEmpty()
        notice = when (answered) {
            Answered.Expired -> Notice.EXPIRED
            Answered.Forbidden -> Notice.FORBIDDEN
            is Answered.Refused -> Notice.REFUSED
            is Answered.None -> if (answered.reason == Lost.CERTIFICATE) Notice.CERTIFICATE else Notice.UNREACHABLE
            else -> Notice.UNEXPECTED
        }
    }
}
