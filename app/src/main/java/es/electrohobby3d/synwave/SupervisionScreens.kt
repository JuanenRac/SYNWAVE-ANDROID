// =============================================================================
// SYNWAVE - SupervisionScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The supervision of the two inputs, drawn: which one is on air, the counters of the output as tiles and each input with
// its state and its figures.
package es.electrohobby3d.synwave

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import es.electrohobby3d.synwave.model.*
import java.util.Locale

@Composable
private fun onAirWords(name: String?): String = when (name) {
    "Primary" -> stringResource(R.string.sup_primary)
    "Backup" -> stringResource(R.string.sup_backup)
    "Silence" -> stringResource(R.string.sup_silence)
    null -> "-"
    else -> name
}

private fun onAirTone(name: String?): Tone = when (name) {
    "Primary" -> Tone.GOOD
    "Backup" -> Tone.WARN
    "Silence" -> Tone.BAD
    else -> Tone.IDLE
}

private fun counterName(key: String): Int = when (key) {
    "good" -> R.string.sup_good
    "damaged" -> R.string.sup_damaged
    "blank" -> R.string.sup_blank
    "lost" -> R.string.sup_lost
    "duplicated" -> R.string.sup_duplicated
    "reordered" -> R.string.sup_reordered
    "restarts" -> R.string.sup_restarts
    else -> R.string.sup_refused
}

@Composable
internal fun SupervisionCard(supervision: InputSupervision, fresh: Boolean) {
    if (!featureOn(Feature.AIR_CHAIN) || !supervision.enabled) return
    val tone = if (!fresh) Tone.IDLE else if (supervision.link != "ok") Tone.WARN else onAirTone(supervision.onAir)
    Panel(stringResource(R.string.sup_title), Icons.Filled.SwapHoriz, tone) {
        if (supervision.link != "ok") {
            Line(R.string.chain_link, stringResource(chainLink(supervision.link)))
            return@Panel
        }
        StateTile(Icons.Filled.SwapHoriz, stringResource(R.string.sup_on_air), onAirWords(supervision.onAir), tone, Modifier.fillMaxWidth())
        val figures = listOf(
            R.string.sup_alarms to supervision.alarms, R.string.sup_changes to supervision.changes,
            R.string.chain_packets to supervision.packetsSent, R.string.chain_errors to supervision.outputErrors,
            R.string.sup_clients to supervision.tcpClients, R.string.sup_refused to supervision.tcpRefused,
        )
        Pairs(figures) { (name, value), place ->
            val warn = name == R.string.sup_alarms && (value ?: 0) > 0
            StateTile(Icons.Filled.Notifications, stringResource(name), value?.toString() ?: "-", if (warn) Tone.WARN else Tone.IDLE, place)
        }
        supervision.inputs.forEachIndexed { index, input ->
            val backup = input.name.lowercase(Locale.ROOT) == "backup" || input.name.isEmpty() && index > 0
            val health = when (input.health) {
                "Healthy" -> Tone.GOOD
                "Faulty" -> Tone.BAD
                else -> Tone.IDLE
            }
            val words = stringResource(
                when (input.health) {
                    "Healthy" -> R.string.sup_healthy
                    "Faulty" -> R.string.sup_faulty
                    else -> R.string.state_unknown
                },
            )
            StateTile(Icons.Filled.Input, stringResource(if (backup) R.string.sup_backup else R.string.sup_primary), words, health, Modifier.fillMaxWidth())
            if (!input.open) Text(stringResource(R.string.sup_closed), color = MaterialTheme.colorScheme.error)
            input.connected?.let { Text(stringResource(if (it) R.string.connected else R.string.not_connected)) }
            input.counters.forEach { (key, value) -> Line(counterName(key), value.toString()) }
            input.silentMs?.let { Line(R.string.sup_quiet, String.format(Locale.getDefault(), "%.1f s", it / 1000.0)) }
        }
    }
}
