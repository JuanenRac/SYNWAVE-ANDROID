// =============================================================================
// SYNWAVE - RecordsController.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Reads history, reports, checks and nodes while their page is on the screen. It only reads.
package es.electrohobby3d.synwave

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.Executor

private const val POINTS = 240

private fun query(value: String): String = URLEncoder.encode(value, "UTF-8")

class RecordsController(private val api: StationApi, private val work: Executor, private val now: () -> Instant = { Instant.now() }) {
    var readings by mutableStateOf<List<Reading>>(emptyList())
        private set
    var catalog by mutableStateOf<Catalog?>(null)
        private set
    var series by mutableStateOf<HistorySeries?>(null)
        private set
    var report by mutableStateOf<MonthlyReport?>(null)
        private set
    var preflight by mutableStateOf<Preflight?>(null)
        private set
    var nodes by mutableStateOf<Nodes?>(null)
        private set

    /** The CSV received and not yet saved to a file. */
    var csv by mutableStateOf<String?>(null)
        private set

    var busy by mutableStateOf(false)
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set
    var detail by mutableStateOf("")
        private set

    private var access: Access? = null

    @Volatile
    private var epoch = 0

    /** Another server or account: what was read belongs to the old one. */
    @Synchronized
    fun use(next: Access?) {
        if (next == access) return
        access = next
        epoch++
        busy = false
        readings = emptyList()
        catalog = null
        series = null
        report = null
        preflight = null
        nodes = null
        csv = null
        notice = null
        detail = ""
    }

    private fun ask(route: String, into: (JSONObject) -> Unit) {
        val at: Access
        val mine: Int
        synchronized(this) {
            at = access ?: return
            mine = epoch
            busy = true
            notice = null
        }
        work.execute {
            val answered = runCatching { api.read(at.target, at.bearer, route) }.getOrNull()
            synchronized(this) {
                if (mine != epoch) return@execute
                busy = false
                if (answered is Answered.Ok) into(answered.value.data) else failed(answered)
            }
        }
    }

    /** The readings that can be drawn, with their names. */
    fun refreshChoices() {
        ask("/api/v1/telemetry/catalog") { catalog = catalogOf(it) }
        ask("/api/v1/telemetry") { readings = readingsOf(it) }
    }

    private fun range(hours: Int): String {
        val end = now().truncatedTo(ChronoUnit.SECONDS)
        return "from=${query(end.minus(hours.toLong(), ChronoUnit.HOURS).toString())}&to=${query(end.toString())}"
    }

    private fun instanceOf(instance: String?): String = instance?.let { "&instance=${query(it)}" }.orEmpty()

    fun showHistory(metric: String, instance: String?, hours: Int) {
        series = null
        ask("/api/v1/history?metric_id=${query(metric)}${instanceOf(instance)}&limit=$POINTS&${range(hours)}") { series = historyOf(it) }
    }

    fun exportHistory(metric: String, instance: String?, hours: Int) {
        val key = if (instance == null) metric else "$metric#$instance"
        ask("/api/v1/history/export?metric_id=${query(key)}&${range(hours)}") { csv = it.optString("csv").ifEmpty { null } }
    }

    fun csvSaved() {
        csv = null
    }

    fun refreshReport() = ask("/api/v1/reports/monthly") { report = reportOf(it) }

    fun refreshPreflight() = ask("/api/v1/preflight") { preflight = preflightOf(it) }

    fun refreshNodes() = ask("/api/nodes") { nodes = nodesOf(it) }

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
