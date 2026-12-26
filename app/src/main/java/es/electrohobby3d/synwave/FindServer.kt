// =============================================================================
// SYNWAVE - FindServer.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Two ways to fill in the server without typing: asking the local network, and the text of the QR of a pairing code. What is
// found fills the fields; the person still saves them.
package es.electrohobby3d.synwave

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.SecureRandom

private const val LISTEN_MS = 1_500
private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

/** Broadcasts the question and waits a moment for the answers. It blocks: not for the screen's thread. */
fun discover(): List<Found> {
    val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    val found = linkedSetOf<Found>()
    try {
        DatagramSocket().use { socket ->
            socket.broadcast = true
            val question = discoveryQuestion(nonce).toByteArray()
            socket.send(DatagramPacket(question, question.size, InetAddress.getByName("255.255.255.255"), DISCOVERY_PORT))
            val end = System.nanoTime() + LISTEN_MS * 1_000_000L
            while (found.size < 8) {
                val left = ((end - System.nanoTime()) / 1_000_000L).toInt()
                if (left <= 0) break
                socket.soTimeout = left
                val packet = DatagramPacket(ByteArray(1024), 1024)
                socket.receive(packet)
                val host = packet.address.hostAddress ?: continue
                foundOf(String(packet.data, 0, packet.length, Charsets.UTF_8), nonce, host)?.let { found.add(it) }
            }
        }
    } catch (_: IOException) {
        // the time is up, or there is no network to ask
    }
    return found.toList()
}

/** Reads the code over HTTPS, pinned to the certificate of the QR when it has one. It blocks. */
fun redeem(http: Http, said: PairText): Boolean {
    val target = Target(said.origin, said.cert.ifEmpty { null }, Path.ETHERNET.name)
    val reply = http.send(target, "GET", "/api/pairing/${said.code}") as? Reply.Got ?: return false
    if (reply.status != 200) return false
    return try {
        JSONObject(reply.body).optJSONObject("data")?.let { pairAgrees(said, it) } == true
    } catch (_: JSONException) {
        false
    }
}

@Composable
internal fun FindServerCard(onFound: (address: String, fingerprint: String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf<List<Found>?>(null) }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var refused by remember { mutableStateOf(false) }
    SettingsCard(stringResource(R.string.find_title), pageIcon(Page.NETWORK)) {
        fun search() {
            busy = true
            scope.launch {
                found = withContext(Dispatchers.IO) { discover() }
                busy = false
            }
        }
        // Newer phones ask before anything on the local network is reached.
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) search() }
        OutlinedButton(enabled = !busy, onClick = {
            if (Build.VERSION.SDK_INT >= 37 && context.checkSelfPermission(LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
                permission.launch(LOCAL_NETWORK)
            } else {
                search()
            }
        }) { Text(stringResource(R.string.find_search)) }
        found?.let { list ->
            if (list.isEmpty()) Text(stringResource(R.string.find_none))
            list.forEach { one ->
                OutlinedButton(onClick = { onFound(one.address, one.cert) }) { Text("${one.name}  ${one.address}") }
                if (one.cert.isNotEmpty()) Text(one.cert, style = MaterialTheme.typography.bodySmall)
            }
            if (list.isNotEmpty()) Text(stringResource(R.string.find_check), style = MaterialTheme.typography.bodySmall)
        }
        PlainField(code, {
            code = it.take(600)
            refused = false
        }, stringResource(R.string.pair_code))
        val said = pairTextOf(code)
        OutlinedButton(enabled = !busy && said != null, onClick = {
            val text = said ?: return@OutlinedButton
            busy = true
            scope.launch {
                val good = withContext(Dispatchers.IO) { redeem(Http(schemesOf(context)) { target, url -> openOn(context.applicationContext, Path.valueOf(target.network), url) }, text) }
                busy = false
                refused = !good
                if (good) {
                    code = ""
                    onFound(text.origin, text.cert)
                }
            }
        }) { Text(stringResource(R.string.pair_use)) }
        if (refused) Text(stringResource(R.string.pair_refused), color = MaterialTheme.colorScheme.error)
    }
}
