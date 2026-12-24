// =============================================================================
// SYNWAVE - WearGateway.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import android.content.Context
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import java.util.concurrent.TimeUnit

private const val WAIT_S = 10L

/**
 * The Data Layer of Wear OS. It only joins applications with the same identifier and signature. The session goes as a
 * request, which is not stored anywhere on the way; the order to erase it is a data item, so that a watch out of reach
 * gets it later.
 */
class WearGateway(private val context: Context) : WatchGateway {
    override fun watches(): List<Watch>? = runCatching {
        val found = Tasks.await(
            Wearable.getCapabilityClient(context).getCapability(WATCH_CAPABILITY, CapabilityClient.FILTER_REACHABLE),
            WAIT_S, TimeUnit.SECONDS,
        )
        found.nodes.map { Watch(it.id, it.displayName) }
    }.getOrNull()

    override fun send(watch: Watch, message: ByteArray): Boolean = runCatching {
        val answer = Tasks.await(Wearable.getMessageClient(context).sendRequest(watch.id, HANDOFF_PATH, message), WAIT_S, TimeUnit.SECONDS)
        answer.firstOrNull() == HANDOFF_KEPT
    }.getOrDefault(false)

    override fun revoke(at: Long) {
        runCatching {
            val request = PutDataMapRequest.create(REVOKE_PATH)
            request.dataMap.putLong(REVOKE_AT, at)
            Tasks.await(Wearable.getDataClient(context).putDataItem(request.asPutDataRequest().setUrgent()), WAIT_S, TimeUnit.SECONDS)
        }
    }
}
