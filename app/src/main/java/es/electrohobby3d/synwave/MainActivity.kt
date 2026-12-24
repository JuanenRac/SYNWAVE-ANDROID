// =============================================================================
// SYNWAVE - MainActivity.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import android.content.Context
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

private fun schemesOf(context: Context): SchemeMemory {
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
        StationApi(httpOf(context)), Executors.newCachedThreadPool(), SystemClock::elapsedRealtime, account::drop, PhonePlayer(httpOf(context)),
    ).also { sharedStation = it }

private fun accountOf(context: Context): AccountController {
    sharedAccount?.let { return it }
    val app = context.applicationContext
    return AccountController(
        SynwaveApi(httpOf(app)),
        CredentialVault(PreferencesStore(app.getSharedPreferences("sign_in", Context.MODE_PRIVATE)), KeystoreBox("synwave-sign-in")),
        Executors.newSingleThreadExecutor(),
    ).also {
        it.watch = HandoffController(WearGateway(app), Executors.newSingleThreadExecutor(), System::currentTimeMillis)
        sharedAccount = it
    }
}

class MainActivity : ComponentActivity() {
    private val tracker = LinkTracker()
    private var book by mutableStateOf(ProfileBook())
    private val settings get() = settingsOf(book.current)
    private lateinit var account: AccountController
    private lateinit var station: StationController
    private lateinit var schemes: SchemeMemory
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
        themeSetting = store.loadTheme()
        AlarmNoticeSetting.load(this)
        setContent {
            val theme = resolveTheme(themeSetting, isSystemInDarkTheme())
            // The icons of the system bars have to stay readable over the page of the theme.
            LaunchedEffect(theme.light) {
                val clear = android.graphics.Color.TRANSPARENT
                val bars = if (theme.light) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            var page by rememberSaveable { mutableStateOf(Page.MAIN) }
            MaterialTheme(colorScheme = theme.colorScheme()) {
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
                            newAlarms.take(station.alarmsRead, station.alarms).forEach { showAlarmNotice(this@MainActivity, it) }
                        }
                    }
                    StopFrame(station, station.stopOn(page)) {
                        if (page == Page.MAIN) {
                            ConnectionScreen(
                                view = tracker.view(endpoints(settings).isNotEmpty(), now),
                                book = book,
                                account = account,
                                localNetworkDenied = localNetworkDenied,
                                theme = themeSetting,
                                onTheme = { chosen ->
                                    store.saveTheme(chosen)
                                    themeSetting = chosen
                                },
                                onBook = { changed ->
                                    store.saveBook(changed)
                                    if (changed.profiles.size < book.profiles.size || changed == ProfileBook()) schemes.forget(hostsOf(book) - hostsOf(changed))
                                    // In this order, so no attempt with the old settings is taken for one with the new ones.
                                    book = changed
                                    tracker.reset()
                                    val places = endpoints(settings).map(::targetOf)
                                    if (account.session?.target !in places) account.drop()
                                    askForLocalNetwork()
                                },
                                onOpen = { page = it },
                            )
                        } else {
                            SubPage(page, account, places, station) { page = Page.MAIN }
                        }
                    }
                }
            }
        }
        if (savedInstanceState == null) askForLocalNetwork()
    }

    /** Asked only once there is somewhere to connect to. */
    private fun askForLocalNetwork() {
        if (Build.VERSION.SDK_INT < LOCAL_NETWORK_SDK || endpoints(settings).isEmpty()) return
        if (checkSelfPermission(LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) permission.launch(LOCAL_NETWORK)
    }

    override fun onStart() {
        super.onStart()
        if (Build.VERSION.SDK_INT >= LOCAL_NETWORK_SDK && checkSelfPermission(LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED) {
            localNetworkDenied = false
        }
        // Only while the application is on screen: nothing is kept open in the background.
        worker = Executors.newSingleThreadScheduledExecutor().also {
            it.scheduleWithFixedDelay(::attempt, 0, PROBE_PERIOD_S, TimeUnit.SECONDS)
        }
    }

    override fun onStop() {
        worker?.shutdownNow()
        worker = null
        station.stopListening()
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
                if (session != null && answer is Attempt.Ok && answer.answer.mute == Mute.REFUSED && account.session === session) account.drop()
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
