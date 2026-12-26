// =============================================================================
// SYNWAVE - SynwaveActivity.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import es.electrohobby3d.synwave.model.Tone
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

private const val PROBE_PERIOD_S = 3L
private const val NOTICE_PERIOD_MS = 10_000L

/** Asked from Android 17 on before an application may reach the local network. */
private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
private const val LOCAL_NETWORK_SDK = 37

/** One for the whole run, so turning the phone does not sign out. */
private var sharedAccount: AccountController? = null
private var sharedStation: StationController? = null
private var sharedAnalyzer: AnalyzerController? = null
private var sharedRecords: RecordsController? = null
private var sharedEditors: EditorsController? = null
private var sharedConsole: ConsoleController? = null
private var sharedEquipment: EquipmentController? = null
private var sharedMux: MuxController? = null
private var sharedLevels: LevelStream? = null

/** The lock of the phone: the rules of the run, the screen over everything and the phone's question of this activity. */
private var sharedPolicy: LockPolicy? = null
private var currentPhone: PhoneLock? = null
private var appLocked by mutableStateOf(false)

/** The splash is shown once for each start of the application. */
private var splashShown = false

/** How often the profile of the unit is read again. */
private const val PROFILE_PERIOD_MS = 10_000L

/** The pages on the bar at the bottom. */
private val TABS = setOf(Page.STATUS, Page.BROADCAST, Page.STATIONS, Page.PROGRAMME, Page.ALARMS, Page.MORE)

private class Section(val page: Page, val label: Int, val icon: ImageVector)

internal fun schemesOf(context: Context): SchemeMemory {
    val preferences = context.applicationContext.getSharedPreferences("schemes", Context.MODE_PRIVATE)
    return SchemeMemory(
        { preferences.getStringSet("https", emptySet()).orEmpty().toSet() },
        { preferences.edit().putStringSet("https", it).apply() },
    )
}

private fun httpOf(context: Context): Http {
    val app = context.applicationContext
    return Http(schemesOf(app)) { target, url -> openOn(app, Path.valueOf(target.network), url) }
}

private fun controllerOf(context: Context, account: AccountController): StationController =
    sharedStation ?: StationController(
        StationApi(httpOf(context)), Executors.newCachedThreadPool(), SystemClock::elapsedRealtime, account::expire, PhonePlayer(httpOf(context)),
    ).also { sharedStation = it }

private fun analyzerControllerOf(context: Context): AnalyzerController =
    sharedAnalyzer ?: AnalyzerController(StationApi(httpOf(context)), Executors.newSingleThreadExecutor()).also { sharedAnalyzer = it }

private fun editorsControllerOf(context: Context): EditorsController =
    sharedEditors ?: EditorsController(StationApi(httpOf(context)), Executors.newSingleThreadExecutor()).also { sharedEditors = it }

private fun consoleControllerOf(context: Context): ConsoleController =
    sharedConsole ?: ConsoleController(StationApi(httpOf(context)), Executors.newSingleThreadExecutor()).also { sharedConsole = it }

private fun equipmentControllerOf(context: Context): EquipmentController =
    sharedEquipment ?: EquipmentController(StationApi(httpOf(context)), Executors.newSingleThreadExecutor()).also {
        it.allows = AppFeatures(PreferencesStore(context.applicationContext.getSharedPreferences("app_choices", Context.MODE_PRIVATE)))::on
        sharedEquipment = it
    }

private fun muxControllerOf(context: Context): MuxController =
    sharedMux ?: MuxController(StationApi(httpOf(context)), Executors.newSingleThreadExecutor()).also {
        it.allows = AppFeatures(PreferencesStore(context.applicationContext.getSharedPreferences("app_choices", Context.MODE_PRIVATE)))::on
        sharedMux = it
    }

private fun levelsOf(context: Context): LevelStream =
    sharedLevels ?: LevelStream(httpOf(context), Executors.newSingleThreadExecutor(), SystemClock::elapsedRealtime).also { sharedLevels = it }

private fun recordsControllerOf(context: Context): RecordsController =
    sharedRecords ?: RecordsController(StationApi(httpOf(context)), Executors.newSingleThreadExecutor()).also { sharedRecords = it }

private fun accountOf(context: Context): AccountController {
    sharedAccount?.let { return it }
    val app = context.applicationContext
    return AccountController(
        SynwaveApi(httpOf(app)),
        CredentialVault(PreferencesStore(app.getSharedPreferences("sign_in", Context.MODE_PRIVATE)), KeystoreBox("synwave-sign-in")),
        Executors.newSingleThreadExecutor(),
        SessionVault(PreferencesStore(app.getSharedPreferences("sessions", Context.MODE_PRIVATE)), KeystoreBox("synwave-session")),
    ).also {
        it.watch = HandoffController(WearGateway(app), Executors.newSingleThreadExecutor(), System::currentTimeMillis)
        sharedAccount = it
    }
}

class SynwaveActivity : ComponentActivity() {
    private val tracker = LinkTracker()
    private var book by mutableStateOf(ProfileBook())
    private val settings get() = settingsOf(book.current)
    private lateinit var account: AccountController
    private lateinit var station: StationController
    private lateinit var schemes: SchemeMemory
    private lateinit var gate: LockGate
    private lateinit var features: AppFeatures
    private var now by mutableLongStateOf(0L)
    private var localNetworkDenied by mutableStateOf(false)
    private var themeSetting by mutableStateOf(DEFAULT_THEME)
    private var worker: ScheduledExecutorService? = null
    private val newAlarms = NewAlarms()
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        localNetworkDenied = !granted
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = SettingsStore(this)
        book = store.loadBook()
        account = accountOf(this)
        station = controllerOf(this, account)
        schemes = schemesOf(this)
        val choices = PreferencesStore(getSharedPreferences("app_choices", Context.MODE_PRIVATE))
        features = AppFeatures(choices)
        station.allows = features::on
        val settingsOfLock = LockSettings(choices)
        val phone = PhoneLock(this)
        currentPhone = phone
        val first = sharedPolicy == null
        val policy = sharedPolicy ?: LockPolicy(settingsOfLock, { currentPhone?.availability() ?: LockAvailability.None }, SystemClock::elapsedRealtime).also { sharedPolicy = it }
        gate = LockGate(policy, settingsOfLock, phone)
        // A new run of the application starts locked when the person chose so, also when the activity is being restored.
        if (first) appLocked = policy.openRequired()
        themeSetting = store.loadTheme()
        AlarmNoticeSetting.load(this)
        if (savedInstanceState == null) restoreSession()
        setContent {
            val theme = resolveTheme(themeSetting, isSystemInDarkTheme())
            // The icons of the system bars have to stay readable over the page of the theme.
            LaunchedEffect(theme.light) {
                val clear = android.graphics.Color.TRANSPARENT
                val bars = if (theme.light) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            var page by rememberSaveable { mutableStateOf(Page.STATUS) }
            // Reading without an account: with a token, or with none.
            var browsing by rememberSaveable { mutableStateOf(false) }
            var splash by remember { mutableStateOf(!splashShown) }
            MaterialTheme(colorScheme = theme.colorScheme()) {
                val equipment = equipmentControllerOf(this@SynwaveActivity)
                CompositionLocalProvider(LocalLockGate provides gate, LocalFeatures provides features, LocalUnit provides equipment.profile) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LaunchedEffect(Unit) {
                        while (true) {
                            now = SystemClock.elapsedRealtime()
                            delay(1_000)
                        }
                    }
                    val places = endpoints(settings).map(::targetOf)
                    // The address that last answered; a typed token is only for reading.
                    val last = tracker.view(places.isNotEmpty(), now).path
                    val access = accessOf(account.session, SessionToken.value, places.firstOrNull { it.network == last?.name } ?: places.firstOrNull())
                    val notify = AlarmNoticeSetting.on
                    SideEffect { station.use(access) }
                    // The profile of the unit, read again now and then: the factory may change it while the page is open.
                    val reads = account.session?.role != AUDITOR
                    LaunchedEffect(access, reads) {
                        while (reads) {
                            equipment.use(access)
                            equipment.refreshProfile()
                            delay(PROFILE_PERIOD_MS)
                        }
                    }
                    val unit = equipment.profile
                    LaunchedEffect(page, unit) { if (!pageShown(unit, page)) page = Page.STATUS }
                    val levels = levelsOf(this@SynwaveActivity)
                    SideEffect { levels.use(access) }
                    // The pages of the station read the transmitter themselves; anywhere else it is read for the stop button.
                    if (page !in STATION_PAGES) {
                        LaunchedEffect(Unit) {
                            while (true) {
                                if (worker != null) station.watchAir()
                                delay(PROBE_PERIOD_S * 1_000)
                            }
                        }
                    }
                    if (notify) {
                        LaunchedEffect(Unit) {
                            while (true) {
                                // Only while the application is on screen, as the probe.
                                if (worker != null) station.watchAlarms()
                                delay(NOTICE_PERIOD_MS)
                            }
                        }
                        LaunchedEffect(station.alarmsRead, station.alarms) {
                            newAlarms.take(station.alarmsRead, station.alarms).forEach { showAlarmNotice(this@SynwaveActivity, it) }
                        }
                    }
                    val view = tracker.view(places.isNotEmpty(), now)
                    val entry = account.session == null && !browsing
                    // Each sign-in and each sign-out starts on the first page.
                    LaunchedEffect(entry) { if (entry) page = Page.STATUS }
                    if (account.session != null && browsing) browsing = false
                    StopFrame(station, station.stopOn(page)) {
                        when {
                            // The stop button stays under it: stopping is never behind the lock.
                            appLocked -> LockScreen(gate, onUnlocked = { appLocked = false }, onPasswordInstead = {
                                passwordInstead()
                                browsing = false
                            })
                            account.restoring -> RestoringScreen()
                            entry -> LoginScreen(view, book, account, localNetworkDenied, onBook = ::useBook, onBrowse = { browsing = true })
                            else -> Shell(
                                page = page,
                                onPage = {
                                    account.clearNotice()
                                    station.clearNotice()
                                    page = it
                                },
                                view = view,
                                canRead = access != null,
                                access = access,
                                theme = themeSetting,
                                onTheme = { chosen ->
                                    store.saveTheme(chosen)
                                    themeSetting = chosen
                                },
                                onSignIn = { browsing = false },
                            )
                        }
                    }
                    if (splash) {
                        SynwaveSplash {
                            splashShown = true
                            splash = false
                        }
                    }
                }
                }
            }
        }
        if (savedInstanceState == null) askForLocalNetwork()
    }

    /** The bar at the top, the page in the middle and the bar of the sections at the bottom. */
    @Composable
    private fun Shell(page: Page, onPage: (Page) -> Unit, view: LinkView, canRead: Boolean, access: Access?, theme: String, onTheme: (String) -> Unit, onSignIn: () -> Unit) {
        var profile by rememberSaveable { mutableStateOf(false) }
        val auditor = account.session?.role == AUDITOR
        val unit = LocalUnit.current
        val sections = listOf(
            Section(Page.STATUS, R.string.page_status, Icons.Filled.Home),
            Section(Page.BROADCAST, R.string.page_broadcast, Icons.Filled.SettingsInputAntenna),
            Section(Page.STATIONS, R.string.page_stations, Icons.Filled.Radio),
            Section(Page.PROGRAMME, R.string.page_programme, Icons.AutoMirrored.Filled.List),
            Section(Page.ALARMS, R.string.page_alarms, Icons.Filled.Notifications),
            Section(Page.MORE, R.string.more, Icons.Filled.Menu),
            // An auditor has only the audit, which is on the system page.
        ).filter { it.page == Page.STATUS || it.page == Page.MORE || (canRead && !auditor) }.filter { pageShown(unit, it.page) }
        val below = page !in TABS
        BackHandler(enabled = below || page != Page.STATUS) { onPage(if (below) Page.MORE else Page.STATUS) }
        if (profile) {
            ProfileDialog(account, onSignIn = {
                profile = false
                onSignIn()
            }, onDismiss = { profile = false })
        }
        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SynwaveLogo(32)
                    Column(Modifier.weight(1f)) {
                        Text("SYNWAVE", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val tone = connectionTone(view.connection)
                            Icon(toneIcon(tone), contentDescription = null, tint = toneColour(tone), modifier = Modifier.size(14.dp))
                            Text(stringResource(stateText(view.connection)), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    val context = this@SynwaveActivity
                    if (simulatedShown(station, analyzerControllerOf(context), recordsControllerOf(context), editorsControllerOf(context), consoleControllerOf(context), equipmentControllerOf(context), muxControllerOf(context))) {
                        SimulatedMark()
                    }
                    IconButton(onClick = { profile = true }) { Icon(Icons.Filled.Person, contentDescription = stringResource(R.string.account)) }
                }
            },
            bottomBar = {
                NavigationBar {
                    sections.forEach { section ->
                        NavigationBarItem(
                            selected = page == section.page || (section.page == Page.MORE && below),
                            onClick = { onPage(section.page) },
                            alwaysShowLabel = false,
                            icon = { Icon(section.icon, contentDescription = stringResource(section.label)) },
                            label = { Text(stringResource(section.label), maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                    }
                }
            },
        ) { padding ->
            // The level stream runs only while a page with meters is shown and the person has not switched it off.
            val metered = (page == Page.STATUS || page == Page.STATIONS) && featureOn(Feature.METERS) && featureOn(Feature.LIVE_METERS)
            val levels = levelsOf(this@SynwaveActivity)
            if (metered) {
                DisposableEffect(Unit) {
                    levels.hold()
                    onDispose { levels.release() }
                }
            }
            // Each page has its own place in its own scroll.
            CompositionLocalProvider(LocalLevels provides levels.takeIf { metered }, LocalNavigate provides onPage) {
            key(page) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (below) TextButton(onClick = { onPage(Page.MORE) }) { Text(stringResource(R.string.back)) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconBadge(pageIcon(page))
                        Text(stringResource(pageTitle(page)), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    when (page) {
                        Page.STATUS -> {
                            ConnectionCard(view, localNetworkDenied)
                            // The main menu: the pages of the bar and the two most used ones behind the last of them.
                            if (canRead && !auditor) {
                                val quick = buildList {
                                    addAll(listOf(Page.BROADCAST, Page.STATIONS, Page.PROGRAMME, Page.ALARMS, Page.SPECTRUM))
                                    if (featureOn(Feature.HISTORY) || featureOn(Feature.REPORT)) add(Page.HISTORY)
                                }
                                quick.filter { pageShown(unit, it) }.chunked(3).forEach { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { to -> MenuTile(pageIcon(to), stringResource(pageTitle(to)), Modifier.weight(1f)) { onPage(to) } }
                                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                            if (canRead && !auditor) PageBody(page, account, station)
                        }
                        Page.MORE -> MorePage(account, canRead, theme, onTheme, onOpen = onPage, onAccount = { profile = true })
                        Page.SPECTRUM -> {
                            val analyzer = analyzerControllerOf(this@SynwaveActivity)
                            SideEffect { analyzer.use(access) }
                            SpectrumPage(analyzer, access?.signedIn == true && (station.may("configure") || station.may("administer")))
                            AnalyzerVerdicts(analyzer)
                        }
                        Page.SERVER -> ServerPage(book, ::useBook)
                        Page.APP -> AppPage()
                        Page.HISTORY, Page.CHECKS, Page.NODES -> {
                            val records = recordsControllerOf(this@SynwaveActivity)
                            SideEffect { records.use(access) }
                            when (page) {
                                Page.HISTORY -> HistoryPage(records, featureOn(Feature.REPORT))
                                Page.CHECKS -> ChecksPage(records)
                                else -> NodesPage(records)
                            }
                        }
                        Page.RDS, Page.POWER, Page.RECEPTION -> {
                            val editors = editorsControllerOf(this@SynwaveActivity)
                            SideEffect { editors.use(access) }
                            when (page) {
                                Page.RDS -> RdsPage(editors)
                                Page.POWER -> PowerPage(editors)
                                else -> ReceptionPage(editors)
                            }
                        }
                        Page.SYNC -> SyncPage(station)
                        Page.MUX -> {
                            val mux = muxControllerOf(this@SynwaveActivity)
                            SideEffect { mux.use(access) }
                            MuxPage(mux)
                        }
                        Page.CONTINUITY, Page.RECORDER, Page.ROLES -> {
                            val equipment = equipmentControllerOf(this@SynwaveActivity)
                            SideEffect { equipment.use(access) }
                            when (page) {
                                Page.CONTINUITY -> ContinuityPage(equipment)
                                Page.RECORDER -> RecorderPage(equipment)
                                else -> RolesPage(equipment)
                            }
                        }
                        Page.SERVER_CONFIG, Page.NETWORK, Page.NOTICES -> {
                            val console = consoleControllerOf(this@SynwaveActivity)
                            SideEffect { console.use(access) }
                            when (page) {
                                Page.SERVER_CONFIG -> ServerConfigPage(console)
                                Page.NETWORK -> NetworkPage(console) { onPage(Page.RECEPTION) }
                                else -> NoticesPage(console)
                            }
                        }
                        Page.ABOUT -> {
                            AboutPage()
                            UnitCard()
                            if (canRead && !auditor) {
                                val console = consoleControllerOf(this@SynwaveActivity)
                                SideEffect { console.use(access) }
                                AboutServer(console, account)
                            }
                        }
                        Page.BROADCAST -> {
                            PageBody(page, account, station)
                            if (featureOn(Feature.CEILING)) {
                                val console = consoleControllerOf(this@SynwaveActivity)
                                SideEffect { console.use(access) }
                                CeilingCard(console)
                            }
                        }
                        else -> PageBody(page, account, station)
                    }
                }
            }
            }
        }
    }

    /** The person cannot give the phone's lock: everything that would sign in by itself is forgotten and the sign-in asks for the password. */
    private fun passwordInstead() {
        account.signOut()
        account.drop()
        listOf("sessions", "sign_in").forEach { getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().apply() }
        SessionToken.value = ""
        appLocked = false
    }

    /** The saved servers changed: what was read and who was signed in belong to the old ones. */
    private fun useBook(changed: ProfileBook) {
        SettingsStore(this).saveBook(changed)
        if (changed.profiles.size < book.profiles.size || changed == ProfileBook()) schemes.forget(hostsOf(book) - hostsOf(changed))
        val other = changed.active != book.active || changed.profiles.size != book.profiles.size
        // In this order, so no attempt with the old settings is taken for one with the new ones.
        book = changed
        tracker.reset()
        val places = endpoints(settings).map(::targetOf)
        if (account.session?.target !in places) account.drop()
        // A saved server with a kept session goes straight in.
        if (other && account.session == null) restoreSession()
        askForLocalNetwork()
    }

    private fun restoreSession() {
        if (account.session == null) account.restore(endpoints(settings).map(::targetOf))
    }

    /** Asked only once there is somewhere to connect to. */
    private fun askForLocalNetwork() {
        if (Build.VERSION.SDK_INT < LOCAL_NETWORK_SDK || endpoints(settings).isEmpty()) return
        if (checkSelfPermission(LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) permission.launch(LOCAL_NETWORK)
    }

    override fun onStart() {
        super.onStart()
        sharedLevels?.foreground(true)
        if (sharedPolicy?.returned() == true) appLocked = true
        if (Build.VERSION.SDK_INT >= LOCAL_NETWORK_SDK && checkSelfPermission(LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED) {
            localNetworkDenied = false
        }
        // Only while the application is on screen: nothing is kept open in the background.
        worker = Executors.newSingleThreadScheduledExecutor().also {
            it.scheduleWithFixedDelay(::attempt, 0, PROBE_PERIOD_S, TimeUnit.SECONDS)
        }
    }

    override fun onStop() {
        sharedLevels?.foreground(false)
        worker?.shutdownNow()
        worker = null
        station.stopListening()
        if (!isChangingConfigurations) sharedPolicy?.left()
        super.onStop()
    }

    private fun attempt() {
        val ticket = tracker.begin()
        val places = endpoints(settings)
        // An unexpected fault must not stop the following attempts.
        val result = try {
            probeAll(places) { place ->
                // The session goes only to the place that gave it; anywhere else gets the token typed for reading.
                val session = account.session?.takeIf { it.target == targetOf(place) }
                // The transmitter is closed to an auditor: asked with that token, the refusal would end the session.
                val bearer = if (session?.role == AUDITOR) "" else session?.token ?: SessionToken.value
                val answer = probe(place, bearer, schemes) { path, url -> openOn(this, path, url) }
                if (session != null && answer is Attempt.Ok && answer.answer.mute == Mute.REFUSED && account.session === session) account.expire()
                answer
            }
        } catch (_: RuntimeException) {
            Attempt.Failed(Failure.UNREACHABLE)
        }
        when (result) {
            is Attempt.Ok -> tracker.succeeded(ticket, result.answer, SystemClock.elapsedRealtime())
            is Attempt.Failed -> tracker.failed(ticket, result.reason)
            null -> Unit
        }
    }
}
