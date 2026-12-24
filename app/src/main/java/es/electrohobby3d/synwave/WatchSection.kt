// =============================================================================
// SYNWAVE - WatchSection.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/** On the account page, while signed in: the button, the question and what came of it. */
@Composable
fun WatchSection(watch: HandoffController, session: Session) {
    if (session.target.pin == null) {
        Text(stringResource(R.string.watch_needs_fingerprint))
        return
    }
    val busy = watch.state == Handover.LOOKING || watch.state == Handover.SENDING
    OutlinedButton(enabled = !busy, onClick = { watch.look(session) }) { Text(stringResource(R.string.watch_send)) }
    val word = when (watch.state) {
        Handover.LOOKING -> R.string.watch_looking
        Handover.SENDING -> R.string.watch_sending
        Handover.SENT -> R.string.watch_sent
        Handover.FAILED -> R.string.watch_failed
        Handover.NO_WATCH -> R.string.watch_none
        Handover.UNAVAILABLE -> R.string.watch_unavailable
        Handover.IDLE, Handover.CONFIRM -> null
    }
    word?.let { Text(stringResource(it)) }
    if (watch.state == Handover.CONFIRM) {
        AlertDialog(
            onDismissRequest = watch::cancel,
            text = { QuestionBody(stringResource(R.string.watch_confirm, watch.watches.joinToString { it.name }, session.target.base), watch::cancel) },
            confirmButton = { TextButton(onClick = { watch.confirm(session) }) { Text(stringResource(R.string.confirm)) } },
            dismissButton = { TextButton(onClick = watch::cancel) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
