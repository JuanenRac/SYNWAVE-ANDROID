// =============================================================================
// SYNWAVE - StationController.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// What the pages of the station show and ask. No order is kept to be sent later.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.Executor

/** Where the pages ask, and with what: a signed in account, or a typed token that only reads. */
data class Access(val target: Target, val bearer: String, val signedIn: Boolean)

fun accessOf(session: Session?, token: String, fallback: Target?): Access? = when {
    session != null -> Access(session.target, session.token, true)
    fallback != null && isToken(token) -> Access(fallback, token, false)
    else -> null
}

private const val CHAIN_PERIOD_MS = 3_000L

enum class Data { STATION, BROADCAST, PROGRAMME, ALARMS, SETTINGS, SYSTEM, STATIONS }

class StationController(
    private val api: StationApi,
    private val work: Executor,
    private val clock: () -> Long,
    private val expired: () -> Unit,
    private val player: StationPlayer = StationPlayer.NONE,
) {
    private var access by mutableStateOf<Access?>(null)

    /** True when there is nothing to ask with: signed out and no token. */
    val signedOut: Boolean get() = access == null

    var me by mutableStateOf<Me?>(null)
        private set
    var station by mutableStateOf<StationState?>(null)
        private set
    private var stationAt by mutableStateOf<Long?>(null)
    /** The transmitter as the broadcast page shows it, from the same reading as [station]. */
    var air by mutableStateOf(Air())
        private set
    /** True only when the server says that arming is switched on. */
    var armOffered by mutableStateOf(false)
        private set
    private var sent by mutableStateOf<AirOrder?>(null)
    private var sending by mutableStateOf(false)
    /** A stop on its way, or one the server did not take; null when the reading tells how it goes. */
    var stopPhase by mutableStateOf<Phase?>(null)
        private set

    @Volatile
    private var stops = 0

    /** How the last order to arm or to go on air goes: what this phone knows first, then what the server says. */
    val lastOrder: AirOrder? get() = sent ?: air.order

    var readings by mutableStateOf<List<Reading>>(emptyList())
        private set
    var fm by mutableStateOf<List<FmChannel>>(emptyList())
        private set
    var dab by mutableStateOf<List<DabChannel>>(emptyList())
    /** Every output; empty with a server that has no overview. */
    var outputs by mutableStateOf<List<Output>>(emptyList())
        private set
    var catalog by mutableStateOf<Catalog?>(null)
        private set
    private var readingsAt by mutableStateOf<Long?>(null)
    private var fmAt by mutableStateOf<Long?>(null)
    private var dabAt by mutableStateOf<Long?>(null)
    /** The DAB+ streaming stations; null until they have been read. */
    var stations by mutableStateOf<StationsView?>(null)
        private set
    /** True when the server has no streaming stations at all: an older one. */
    var stationsMissing by mutableStateOf(false)
        private set
    /** True when the station service did not answer the last time: what is shown may be old. */
    var stationsSilent by mutableStateOf(false)
        private set
    /** When the stations were last read. */
    var stationsAt by mutableStateOf<Long?>(null)
        private set
    /** The station heard on this phone, or null. */
    var listening by mutableStateOf<Int?>(null)
        private set
    var listenFailed by mutableStateOf(false)
        private set
    private var listens = 0
    /** The switches of this phone; a change that is off is not sent. */
    var allows: (Feature) -> Boolean = { false }
    /** What the broadcasting chain says of itself; null until read, or with a server without the route. */
    var onAirChain by mutableStateOf<OnAirChain?>(null)
        private set
    /** The network settings of the DAB chain; null until read, or with a server without the route. */
    var chain by mutableStateOf<ChainNetwork?>(null)
        private set
    private var chainAt by mutableStateOf<Long?>(null)
    private var chainAsked: Long? = null
    /** Changes with the server or the account, so that a draft is never sent to another one. */
    val server: Any? get() = access

    var alarms by mutableStateOf<List<Alarm>>(emptyList())
        private set
    /** The emergency warning; null with a server that has none. */
    var ews by mutableStateOf<Ews?>(null)
        private set
    var events by mutableStateOf<List<Event>>(emptyList())
        private set
    /** False until the alarms of the current server have been read. */
    var alarmsRead by mutableStateOf(false)
        private set
    var programme by mutableStateOf<Programme?>(null)
        private set
    var preview by mutableStateOf<List<Change>>(emptyList())
        private set
    var timetable by mutableStateOf<Timetable?>(null)
        private set
    var settings by mutableStateOf<Map<String, String>?>(null)
        private set
    var transaction by mutableStateOf<Transaction?>(null)
        private set
    var info by mutableStateOf<SystemInfo?>(null)
        private set
    var log by mutableStateOf<List<String>>(emptyList())
        private set
    var audit by mutableStateOf<List<String>>(emptyList())
        private set
    var auditCheck by mutableStateOf<AuditCheck?>(null)
        private set

    /** True when the server has no check of the audit chain. */
    var auditUnchecked by mutableStateOf(false)
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set
    var detail by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set

    /** Kept until the server has the transaction, so that asking again cannot create a second one. */
    private var txnId = newTxnId()

    @Volatile
    private var epoch = 0
    private var reading = false
    private var watching = false
    private var watchingAir = false

    private fun newTxnId() = "android-" + newIdentifier().take(16)

    /** Another server, account or token: nothing read from the old one is kept. */
    @Synchronized
    fun use(next: Access?) {
        if (next == access) return
        access = next
        epoch++
        stopListening()
        listenFailed = false
        stations = null
        onAirChain = null
        stationsMissing = false
        stationsSilent = false
        stationsAt = null
        chain = null
        chainAt = null
        chainAsked = null
        me = null
        station = null
        stationAt = null
        air = Air()
        armOffered = false
        sent = null
        sending = false
        stopPhase = null
        readings = emptyList()
        fm = emptyList()
        dab = emptyList()
        outputs = emptyList()
        catalog = null
        readingsAt = null
        fmAt = null
        dabAt = null
        alarms = emptyList()
        alarmsRead = false
        watching = false
        watchingAir = false
        events = emptyList()
        ews = null
        programme = null
        preview = emptyList()
        timetable = null
        settings = null
        transaction = null
        info = null
        log = emptyList()
        audit = emptyList()
        auditCheck = null
        auditUnchecked = false
        busy = false
        reading = false
        txnId = newTxnId()
        clearNotice()
    }

    fun clearNotice() {
        notice = null
        detail = ""
    }

    /** What the screen may offer. The server decides again on every request. */
    fun may(permission: String): Boolean {
        val who = me ?: return false
        return permission in who.permissions && (permission == READ || access?.signedIn == true)
    }

    /** The account reads the audit and may not read the status. */
    val auditOnly: Boolean get() = me?.permissions?.let { AUDIT in it && READ !in it } == true

    /** The server program is only for a signed in administrator. */
    val administrator: Boolean get() = access?.signedIn == true && me?.role == "administrator"

    /** False when the last reading of the transmitter is too old to act on. */
    fun fresh(): Boolean = recent(stationAt)

    /** Each kind of live reading ages on its own: one that stops arriving is shown as old. */
    fun readingsFresh(): Boolean = recent(readingsAt)
    fun fmFresh(): Boolean = recent(fmAt)
    fun dabFresh(): Boolean = recent(dabAt)
    fun stationsFresh(): Boolean = !stationsSilent && recent(stationsAt)
    fun chainFresh(): Boolean = recent(chainAt)

    /** Who may configure or administer changes the streaming stations. */
    fun mayChangeStations(): Boolean = may(CONFIGURE) || may(ADMINISTER)

    /** The network settings of the streaming stations, on a person's confirmation. The inputs belong to each station. */
    fun saveStationNetwork(net: NetSettings) {
        val view = stations ?: return
        if (!allows(Feature.STATION_NETWORK) || view.report?.network == null) return
        if (netProblem(net.copy(inputs = emptyList())) != null || (!view.mayNetwork && !net.turnsOff)) return
        stationOrder("/api/stations/network", net.toJson(withInputs = false).toString())
    }

    /** The external encoder of one station, on a person's confirmation; an off one takes it away. */
    fun saveExternal(id: Int, external: ExternalEncoder) {
        val view = stations ?: return
        val report = view.report ?: return
        if (!allows(Feature.EXTERNAL_ENCODER) || !view.mayEdit || report.stations.none { it.id == id }) return
        if (!external.valid || (!external.off && external.kind !in report.externalInputs)) return
        stationOrder("/api/stations/$id", JSONObject().put("external_encoder", external.literal()).toString())
    }

    /** Whether the DAB chain takes network settings from this phone now. */
    /**
     * The encoder of one station (empty for the general one) and, when the service takes it, its psychoacoustic model, on a
     * person's confirmation.
     */
    fun saveEncoder(id: Int, encoder: String, psyModel: String?) {
        val offered = stations?.report?.encoders ?: return
        if (!mayChangeStations() || offered.installed == null) return
        val body = JSONObject().put("encoder", encoder)
        if (offered.takesPsy && psyModel != null) body.put("psy_model", psyModel)
        stationOrder("/api/stations/$id", body.toString())
    }

    /** The DAB language code of one station; it restarts the multiplexer, so the person confirms it. */
    fun saveLanguage(id: Int, code: Int) {
        if (!mayChangeStations() || code !in DAB_LANGUAGES) return
        stationOrder("/api/stations/$id", JSONObject().put("language", code).toString())
    }

    /**
     * The loudness leveller of one station, or of the whole multiplex when [id] is null; empty takes the general one. The
     * audio restarts, so the person confirms it.
     */
    fun saveLeveller(id: Int?, leveller: String) {
        val view = stations ?: return
        val report = view.report ?: return
        if (!allows(Feature.STATION_LEVELLER) || !view.mayEdit || report.levellers == null) return
        if (leveller.isNotEmpty() && leveller !in STATION_LEVELLERS) return
        if (id != null && report.stations.none { it.id == id }) return
        val route = if (id == null) "/api/stations/leveller" else "/api/stations/$id"
        stationOrder(route, JSONObject().put("leveller", leveller).toString())
    }

    fun canChangeChain(): Boolean = chain?.let {
        allows(Feature.CHAIN_NETWORK) && may(CONFIGURE) && chainFresh() && it.enabled && it.canApply && it.takesNetwork && it.inUse != null
    } == true

    /** Replaces the whole network object of the chain, on a person's confirmation. */
    fun saveChainNetwork(net: NetSettings) {
        if (!canChangeChain() || busy || !fresh() || netProblem(net) != null) return
        chainAsked = null
        order(chainNetworkCommand(net), CONFIGURE, Data.STATIONS)
    }

    /** Stopping is never held back by the switch of the server; starting is. */
    fun saveOutput(running: Boolean) {
        val view = stations ?: return
        if (view.report?.multiplex?.on == null || running && !view.mayOutput) return
        stationOrder("/api/stations/output", JSONObject().put("running", running).toString())
    }

    fun loadMultiplex(name: String) {
        val view = stations ?: return
        if (!view.maySetups || view.report?.multiplex?.saved?.any { it.name == name } != true) return
        stationOrder("/api/stations/setups", JSONObject().put("action", "load").put("name", name).toString())
    }

    private fun stationOrder(route: String, body: String) {
        val at = access ?: return
        if (!mayChangeStations() || busy || !stationsFresh()) return
        val mine = epoch
        busy = true
        clearNotice()
        work.execute {
            val answered = runCatching { api.station(at.target, at.bearer, route, body) }.getOrElse { Answered.Refused("") }
            val taken = done(mine, answered) { notice = Notice.DONE }
            synchronized(this) { if (mine == epoch) busy = false }
            if (taken) refresh(Data.STATIONS)
        }
    }

    /** The chain is read less often than the meters of the stations. */
    private fun readChain(at: Access, mine: Int) {
        if (chainAsked?.let { clock() - it < CHAIN_PERIOD_MS } == true) return
        chainAsked = clock()
        var multiplex: JSONObject? = null
        getOffered(at, mine, "/api/v1/dab/multiplex") { multiplex = it.data }
        val said = multiplex ?: return
        var telemetry: JSONObject? = null
        getOffered(at, mine, "/api/v1/telemetry/dab") { telemetry = it.data }
        synchronized(this) {
            if (mine == epoch) {
                chain = chainNetworkOf(said, telemetry)
                chainAt = clock()
            }
        }
    }

    /** Starts to hear [id], or stops when it is the one being heard. It only reads. */
    @Synchronized
    fun listen(id: Int) {
        val at = access ?: return
        val again = listening == id
        stopListening()
        listenFailed = false
        if (again || !may(READ)) return
        val mine = ++listens
        listening = id
        player.start(at.target, at.bearer, id) { failed ->
            synchronized(this) {
                if (mine == listens) {
                    listening = null
                    listenFailed = failed
                }
            }
        }
    }

    @Synchronized
    fun stopListening() {
        listens++
        listening = null
        player.stop()
    }

    private fun readStations(at: Access, mine: Int) {
        if (mine != epoch) return
        val answered = api.read(at.target, at.bearer, "/api/stations")
        synchronized(this) {
            if (mine != epoch) return
            if (answered is Answered.Refused && answered.reason == "NOT_FOUND") {
                stationsMissing = true
                return
            }
            if (answered is Answered.Refused && "stations_not_answering" in answered.reason) {
                stationsSilent = true
                return
            }
        }
        done(mine, answered) {
            stations = stationsOf(it.data)
            stationsMissing = false
            stationsSilent = false
            stationsAt = clock()
        }
    }

    private fun recent(at: Long?): Boolean = at?.let { clock() - it <= STALE_AFTER_MS } == true

    private fun <T> done(mine: Int, answered: Answered<T>, ok: (T) -> Unit): Boolean {
        synchronized(this) {
            if (mine != epoch) return false
            when (answered) {
                is Answered.Ok -> {
                    ok(answered.value)
                    return true
                }
                Answered.Expired -> notice = Notice.EXPIRED
                Answered.Forbidden -> notice = Notice.FORBIDDEN
                is Answered.Refused -> if (answered.reason == "NOT_FOUND") notice = Notice.NOT_OFFERED else {
                    detail = answered.reason
                    notice = Notice.REFUSED
                }
                is Answered.None -> notice = when (answered.reason) {
                    Lost.UNREACHABLE -> Notice.UNREACHABLE
                    Lost.CERTIFICATE -> Notice.CERTIFICATE
                    Lost.NO_NETWORK -> Notice.NO_NETWORK
                    Lost.TOO_LARGE -> Notice.TOO_LARGE
                    Lost.DOWNGRADE -> Notice.DOWNGRADE
                }
            }
            Unit
        }
        if (answered == Answered.Expired && access?.signedIn == true) expired()
        return false
    }

    private fun get(at: Access, mine: Int, route: String, keep: (Envelope) -> Unit): Boolean =
        mine == epoch && done(mine, api.read(at.target, at.bearer, route), keep)

    /** As [get], but a server that does not have the route is not reported: the page shows what there is. */
    private fun getOffered(at: Access, mine: Int, route: String, keep: (Envelope) -> Unit) {
        if (mine != epoch) return
        val answered = api.read(at.target, at.bearer, route)
        if (answered is Answered.Refused && answered.reason == "NOT_FOUND") return
        done(mine, answered, keep)
    }

    /** The live readings, only read. The names of the quantities are asked once for each server. */
    private fun readLive(at: Access, mine: Int) {
        if (catalog == null) getOffered(at, mine, "/api/v1/telemetry/catalog") { catalog = catalogOf(it.data) }
        get(at, mine, "/api/v1/telemetry") {
            readings = readingsOf(it.data)
            readingsAt = clock()
        }
        getOffered(at, mine, "/api/v1/telemetry/fm") {
            fm = fmChannelsOf(it.data)
            fmAt = clock()
        }
        getOffered(at, mine, "/api/v1/outputs") { outputs = outputsOf(it.data) }
        getOffered(at, mine, "/api/v1/telemetry/dab") {
            dab = dabChannelsOf(it.data)
            dabAt = clock()
        }
    }

    /** Reads what a page shows. One reading at a time: a slow server is not asked again on top. */
    fun refresh(what: Data) {
        val at: Access
        val mine: Int
        synchronized(this) {
            at = access ?: return
            if (reading) return
            reading = true
            mine = epoch
        }
        work.execute {
            try {
                if (me == null && !get(at, mine, "/api/v1/me") { me = meOf(it.data) }) return@execute
                load(at, mine, what)
            } catch (_: RuntimeException) {
                synchronized(this) { if (mine == epoch) notice = Notice.UNEXPECTED }
            } finally {
                synchronized(this) { if (mine == epoch) reading = false }
            }
        }
    }

    /** Reads only the alarms, for the notices. A failure says nothing: the pages tell what cannot be reached. */
    fun watchAlarms() {
        val at: Access
        val mine: Int
        synchronized(this) {
            at = access ?: return
            if (watching || auditOnly) return
            watching = true
            mine = epoch
        }
        work.execute {
            val answered = runCatching { api.read(at.target, at.bearer, "/api/v1/alarms") }.getOrNull()
            synchronized(this) {
                if (mine == epoch) {
                    if (answered is Answered.Ok) keepAlarms(answered.value)
                    watching = false
                }
            }
        }
    }

    /** Reads only the transmitter, so that the stop button can appear on any screen. A failure says nothing. */
    fun watchAir() {
        val at: Access
        val mine: Int
        synchronized(this) {
            at = access ?: return
            if (!at.signedIn || watchingAir || auditOnly) return
            watchingAir = true
            mine = epoch
        }
        work.execute {
            try {
                if (me == null) {
                    val who = api.read(at.target, at.bearer, "/api/v1/me")
                    synchronized(this) { if (mine == epoch && who is Answered.Ok) me = meOf(who.value.data) }
                }
                if (mine != epoch || me == null || auditOnly) return@execute
                val before = stops
                val answered = api.read(at.target, at.bearer, "/api/v1/system")
                synchronized(this) {
                    // A reading asked before a stop or an order must not undo what their answers say.
                    val current = mine == epoch && before == stops && !sending && stopPhase != Phase.REQUESTED
                    if (current && answered is Answered.Ok) keepStation(answered.value)
                }
            } catch (_: RuntimeException) {
                // The pages of the station tell what cannot be reached.
            } finally {
                synchronized(this) { if (mine == epoch) watchingAir = false }
            }
        }
    }

    private fun keepStation(envelope: Envelope) {
        station = stationOf(envelope.data)
        air = airOf(envelope.data.optJSONObject("transmitter") ?: JSONObject(), envelope.bootId)
        stationAt = clock()
    }

    private fun keepAlarms(envelope: Envelope) {
        alarms = alarmsOf(envelope.data)
        alarmsRead = true
    }

    private fun readAudit(at: Access, mine: Int) {
        if (!may(AUDIT) || mine != epoch) return
        get(at, mine, "/api/v1/audit/events") { audit = auditOf(it.data).takeLast(100) }
        val answered = api.read(at.target, at.bearer, "/api/v1/audit/verify")
        if (answered is Answered.Refused && answered.reason == "NOT_FOUND") {
            synchronized(this) {
                if (mine == epoch) {
                    auditCheck = null
                    auditUnchecked = true
                }
            }
        } else {
            done(mine, answered) {
                auditCheck = auditCheckOf(it.data)
                auditUnchecked = false
            }
        }
    }

    private fun load(at: Access, mine: Int, what: Data) {
        if (auditOnly) {
            if (what == Data.SYSTEM) readAudit(at, mine)
            return
        }
        val alive = get(at, mine, "/api/v1/system") {
            keepStation(it)
            // A reading that works again takes away the word that it did not.
            if (notice == Notice.UNREACHABLE || notice == Notice.NO_NETWORK) clearNotice()
        }
        if (!alive) return
        when (what) {
            Data.STATIONS -> {
                readStations(at, mine)
                readChain(at, mine)
            }
            Data.BROADCAST -> {
                getOffered(at, mine, "/api/v1/capabilities") { armOffered = it.data.optBoolean("arm") }
                getOffered(at, mine, "/api/broadcast") { onAirChain = onAirChainOf(it.data) }
            }
            Data.STATION -> {
                readLive(at, mine)
                get(at, mine, "/api/v1/alarms") { keepAlarms(it) }
            }
            Data.PROGRAMME -> {
                get(at, mine, "/api/v1/programme") { programme = programmeOf(it.data) }
                get(at, mine, "/api/v1/programme/timetable") { timetable = timetableOf(it.data) }
                get(at, mine, "/api/v1/programme/preview?days=7") { preview = previewOf(it.data) }
            }
            Data.ALARMS -> {
                getOffered(at, mine, "/api/v1/ews") { ews = ewsOf(it.data) }
                var boot = ""
                get(at, mine, "/api/v1/alarms") {
                    keepAlarms(it)
                    boot = it.bootId
                }
                if (boot.isNotEmpty()) {
                    get(at, mine, "/api/v1/events?boot_id=${URLEncoder.encode(boot, "UTF-8")}&sequence=0") { events = eventsOf(it.data) }
                }
            }
            Data.SETTINGS -> {
                get(at, mine, "/api/v1/configs") { settings = currentSettingsOf(it.data) }
                val open = transaction?.takeIf { stepsFor(it.state).isNotEmpty() } ?: return
                get(at, mine, "/api/v1/config-transactions/${URLEncoder.encode(open.id, "UTF-8")}") { transaction = transactionOf(it.data) }
            }
            Data.SYSTEM -> {
                if (administrator) {
                    get(at, mine, "/api/admin/system") { info = systemInfoOf(it.data) }
                    get(at, mine, "/api/admin/system/logs") { log = linesOf(it.data).takeLast(100) }
                }
                readAudit(at, mine)
            }
        }
    }

    /**
     * Sends one order, now or not at all. [urgent] is the request to mute: it does not wait for another order or for a
     * fresh reading.
     */
    private fun order(command: Command, permission: String, after: Data, urgent: Boolean = false, ok: (JSONObject) -> Unit = {}) {
        val at = access ?: return
        val actor = me?.actor ?: return
        if (!may(permission) || (!urgent && (busy || !fresh()))) return
        val mine = epoch
        busy = true
        clearNotice()
        work.execute {
            val answered = runCatching { api.send(at.target, at.bearer, actor, command) }.getOrElse { Answered.Refused("") }
            val sent = done(mine, answered) {
                notice = Notice.DONE
                it.data.optJSONObject("resource")?.let(ok)
            }
            synchronized(this) { if (mine == epoch) busy = false }
            if (sent) refresh(after)
        }
    }

    /**
     * Switches one output on or off, on a person's confirmation: its setting, written on the generation in force. The
     * server applies its own rules; nothing here arms or transmits.
     */
    fun switchOutput(output: Output) {
        val at = access ?: return
        val actor = me?.actor ?: return
        if (!may(CONFIGURE) || busy || !fresh()) return
        val mine = epoch
        busy = true
        clearNotice()
        work.execute {
            var generation: Long? = null
            get(at, mine, "/api/v1/settings") { generation = it.data.optLong("generation") }
            generation?.let { base ->
                val command = settingCommand(base, output.setting, !output.enabled)
                val answered = runCatching { api.send(at.target, at.bearer, actor, command) }.getOrElse { Answered.Refused("") }
                done(mine, answered) { notice = Notice.DONE }
            }
            synchronized(this) { if (mine == epoch) busy = false }
            refresh(Data.STATION)
        }
    }

    /** True while there is, or may be, something to stop. */
    val stopShown: Boolean get() = air.live || sending || sent?.phase == Phase.UNCONFIRMED

    /**
     * Whether the stop button is on [page]: always on the broadcast page, and on every other screen while there is
     * something to stop. Outside the pages of the station only for who may stop.
     */
    fun stopOn(page: Page): Boolean = page == Page.BROADCAST || (stopShown && (page in STATION_PAGES || mayStop))

    /** True when there is a session to stop with. The server decides again on the request. */
    val mayStop: Boolean get() = access?.signedIn == true && (me == null || may(INHIBIT))

    fun canArm(): Boolean = may(ARM) && armOffered && fresh() && !sending && air.state == DISARMED_READY && air.order?.phase != Phase.REQUESTED

    fun canActivate(arming: Arming): Boolean =
        may(TRANSMIT) && armOffered && fresh() && !sending && air.order?.phase != Phase.REQUESTED &&
            air.arming?.let { it.id == arming.id && it.digest == arming.digest } == true

    /** The first step, on a person's confirmation. */
    fun requestArm(destination: Destination) {
        val generation = station?.generation ?: return
        if (canArm()) airOrder(OrderKind.ARM, armCommand(generation, air.bootId, destination))
    }

    /** The second step: confirms the arming that the person has read, if it is still the one in force. */
    fun requestActivate(arming: Arming) {
        if (canActivate(arming)) airOrder(OrderKind.ACTIVATE, activateCommand(arming))
    }

    /** Sends one order to arm or to go on air, once. Without an answer it stays unconfirmed: it is never sent again. */
    private fun airOrder(kind: OrderKind, command: Command) {
        val at = access ?: return
        val actor = me?.actor ?: return
        val mine = epoch
        val before = stops
        sending = true
        sent = AirOrder(kind, Phase.REQUESTED)
        stopPhase = null
        clearNotice()
        work.execute {
            val answered = runCatching { api.send(at.target, at.bearer, actor, command) }.getOrElse { Answered.None(Lost.UNREACHABLE) }
            synchronized(this) {
                if (mine == epoch) {
                    sending = false
                    sent = when (answered) {
                        is Answered.Ok -> {
                            air = airOf(answered.value.data.optJSONObject("resource") ?: JSONObject(), air.bootId)
                            null
                        }
                        is Answered.Refused -> AirOrder(kind, Phase.REFUSED, answered.reason)
                        is Answered.None -> AirOrder(kind, Phase.UNCONFIRMED)
                        else -> AirOrder(kind, Phase.REFUSED)
                    }
                }
            }
            done(mine, answered) {}
            // A stop pressed while this order was on its way may have arrived first: it is asked again.
            if (stops != before) sendStop(at, actor, mine)
            refresh(Data.BROADCAST)
        }
    }

    /** Stops with a question open: the question is answered with [no], so what it asked about is not done. */
    fun stopInsteadOf(no: () -> Unit) {
        stopEmission()
        no()
    }

    /** Stops: no confirmation, no wait for another order or for a fresh reading. It can only take RF away. */
    fun stopEmission() {
        val at = access ?: return
        if (!mayStop) return
        val known = me?.actor
        val mine = epoch
        stops++
        sent = null
        stopPhase = Phase.REQUESTED
        clearNotice()
        work.execute {
            var actor = known
            if (actor == null) get(at, mine, "/api/v1/me") { actor = meOf(it.data).actor }
            val name = actor
            if (name == null) {
                synchronized(this) { if (mine == epoch) stopPhase = Phase.UNCONFIRMED }
            } else {
                sendStop(at, name, mine)
            }
            refresh(Data.BROADCAST)
        }
    }

    private fun sendStop(at: Access, actor: String, mine: Int) {
        val answered = runCatching { api.send(at.target, at.bearer, actor, stopCommand()) }.getOrElse { Answered.None(Lost.UNREACHABLE) }
        synchronized(this) {
            if (mine == epoch) {
                stopPhase = when (answered) {
                    is Answered.Ok -> {
                        air = airOf(answered.value.data.optJSONObject("resource") ?: JSONObject(), air.bootId)
                        null
                    }
                    is Answered.None -> Phase.UNCONFIRMED
                    else -> Phase.REFUSED
                }
            }
        }
        done(mine, answered) {}
    }

    /** Asks to mute. It can only take RF away. */
    fun requestMute() = order(muteCommand(), INHIBIT, Data.STATION, urgent = true)

    /** The order of a person, once confirmed. The server refuses it while a DAB channel is enabled. */
    fun renewHoldover() {
        if (station?.referenceLost == true) order(renewHoldoverCommand(), ARM, Data.STATION)
    }

    /** Ends the warning that is on; there is no way to launch one from here. */
    fun endEws() {
        if (ews?.active == true) order(endEwsCommand(), PROGRAMME, Data.ALARMS)
    }

    fun acknowledge(alarm: Alarm) {
        if (alarm.acknowledgedBy == null) order(acknowledgeCommand(alarm.id), ACKNOWLEDGE, Data.ALARMS)
    }

    fun clearFault(alarm: Alarm) {
        if (alarm.active && alarm.latched) order(clearFaultCommand(alarm.id), CLEAR_FAULT, Data.ALARMS)
    }

    fun override(fields: Fields, minutes: Int?) {
        if (!fields.isEmpty && (minutes == null || minutes in 1..10_080)) order(overrideCommand(fields, minutes), PROGRAMME, Data.PROGRAMME)
    }

    fun release() = order(releaseCommand(), PROGRAMME, Data.PROGRAMME)

    /** [table] is the timetable the edit was made on: the server refuses it when another one is in force. */
    fun save(table: Timetable, entry: Entry, remove: Boolean = false) {
        if (!remove && !isComplete(entry)) return
        order(timetableCommand(table.revision, table.with(entry, remove)), CONFIGURE, Data.PROGRAMME)
    }

    fun create(rows: List<SettingRow>): Boolean {
        val values = settingsFrom(rows) ?: return false
        val generation = station?.generation ?: return false
        order(createCommand(txnId, generation, values), CONFIGURE, Data.SETTINGS) { transaction = transactionOf(it) }
        return true
    }

    fun step(step: String) {
        val open = transaction ?: return
        if (step !in stepsFor(open.state)) return
        order(stepCommand(open.id, step), CONFIGURE, Data.SETTINGS) { transaction = transactionOf(it) }
    }

    /** Leaves a finished transaction and allows a new one. */
    fun nextTransaction() {
        if (transaction?.let { stepsFor(it.state).isEmpty() } != true) return
        transaction = null
        txnId = newTxnId()
    }

    fun restart() {
        val at = access ?: return
        if (!administrator || info?.restartAvailable != true || busy || !fresh()) return
        val mine = epoch
        busy = true
        clearNotice()
        work.execute {
            val answered = runCatching { api.restart(at.target, at.bearer) }.getOrElse { Answered.Refused("") }
            done(mine, answered) { notice = Notice.DONE }
            synchronized(this) { if (mine == epoch) busy = false }
        }
    }
}
