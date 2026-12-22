// =============================================================================
// SYNWAVE - MainActivity.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

private const val PROBE_PERIOD_S = 3L

/** Asked from Android 17 on before an application may reach the local network. */
private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
private const val LOCAL_NETWORK_SDK = 37

class MainActivity : ComponentActivity() {
    private val tracker = LinkTracker()
    private var settings by mutableStateOf(ServerSettings())
    private var now by mutableLongStateOf(0L)
    private var localNetworkDenied by mutableStateOf(false)
    private var themeSetting by mutableStateOf(DEFAULT_THEME)
    private var worker: ScheduledExecutorService? = null
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        localNetworkDenied = !granted
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = SettingsStore(this)
        settings = store.load()
        themeSetting = store.loadTheme()
        setContent {
            val theme = resolveTheme(themeSetting, isSystemInDarkTheme())
            // The icons of the system bars have to stay readable over the page of the theme.
            LaunchedEffect(theme.light) {
                val clear = android.graphics.Color.TRANSPARENT
                val bars = if (theme.light) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            MaterialTheme(colorScheme = theme.colorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LaunchedEffect(Unit) {
                        while (true) {
                            now = SystemClock.elapsedRealtime()
                            delay(1_000)
                        }
                    }
                    ConnectionScreen(
                        view = tracker.view(endpoints(settings).isNotEmpty(), now),
                        saved = settings,
                        localNetworkDenied = localNetworkDenied,
                        theme = themeSetting,
                        onTheme = { chosen ->
                            store.saveTheme(chosen)
                            themeSetting = chosen
                        },
                        onSave = { changed ->
                            store.save(changed)
                            // In this order, so no attempt with the old settings is taken for one with the new ones.
                            settings = changed
                            tracker.reset()
                            askForLocalNetwork()
                        },
                    )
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
        super.onStop()
    }

    private fun attempt() {
        val ticket = tracker.begin()
        val places = endpoints(settings)
        // An unexpected fault must not stop the following attempts.
        val result = try {
            probeAll(places) { place -> probe(place, SessionToken.value) { path, url -> openOn(this, path, url) } }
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
