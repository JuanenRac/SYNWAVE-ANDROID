// =============================================================================
// SYNWAVE - LiveLevels.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Keeps the level stream open while a page with meters is on the screen, and hands each meter its newest level.
package es.electrohobby3d.synwave

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import java.util.concurrent.Executor

private const val RETRY_MS = 3_000L
private const val REFUSED_MS = 15_000L
private const val ROUTE = "/api/levels/stream?rate=20&kinds=station,chain,fm_audio"

class LevelStream(private val http: Http, private val work: Executor, private val clock: () -> Long) {
    private var meters by mutableStateOf<Map<String, LiveMeter>>(emptyMap())
    private var at by mutableStateOf<Long?>(null)

    @Volatile
    private var access: Access? = null

    @Volatile
    private var holders = 0

    @Volatile
    private var running = false

    @Volatile
    private var shown = true

    /** Off the screen nothing is kept open. */
    @Synchronized
    fun foreground(on: Boolean) {
        shown = on
        if (on) start() else forget()
    }

    /** The meter of this id while the stream is fresh, else null. */
    fun meter(id: String): LiveMeter? {
        val read = at ?: return null
        return if (clock() - read <= LIVE_STALE_MS) meters[id] else null
    }

    @Synchronized
    fun use(next: Access?) {
        if (next == access) return
        access = next
        forget()
        start()
    }

    /** A page with meters appeared. */
    @Synchronized
    fun hold() {
        holders++
        start()
    }

    @Synchronized
    fun release() {
        if (holders > 0) holders--
        if (holders == 0) forget()
    }

    private fun forget() {
        meters = emptyMap()
        at = null
    }

    private fun start() {
        if (running || !shown || holders == 0 || access == null) return
        running = true
        work.execute(::run)
    }

    private fun run() {
        while (true) {
            val here = synchronized(this) {
                if (!shown || holders == 0 || access == null) {
                    running = false
                    return
                }
                access!!
            }
            val wanted = { shown && holders > 0 && access == here }
            val reply = runCatching {
                http.stream(here.target, ROUTE, here.bearer) { input ->
                    readEvents(input, wanted) { event, data ->
                        if (event == "levels") levelFrameOf(data)?.let {
                            meters = it
                            at = clock()
                        }
                    }
                }
            }.getOrNull()
            forget()
            if (!wanted()) continue
            // an older server, or the stream switched off there: the meters stay with the readings of the page
            val refused = reply is Reply.Got && reply.status != 200
            try {
                Thread.sleep(if (refused) REFUSED_MS else RETRY_MS)
            } catch (_: InterruptedException) {
                synchronized(this) { running = false }
                return
            }
        }
    }
}

/** The stream of this screen; null in a preview, in a test and with the fast meters switched off. */
val LocalLevels = compositionLocalOf<LevelStream?> { null }
