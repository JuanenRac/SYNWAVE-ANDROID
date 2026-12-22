// =============================================================================
// SYNWAVE - ServerClient.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import java.net.URLConnection
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.X509TrustManager

private const val TIMEOUT_MS = 4_000
private const val ANSWER_MAX = 4_096
private const val TRANSMITTER_MAX = 16_384

/** What the server answered and over which path. */
data class Answer(val path: Path, val version: String, val mute: Mute = Mute.NO_TOKEN)

/** The result of one attempt: an answer, or the reason there is none. */
sealed interface Attempt {
    data class Ok(val answer: Answer) : Attempt
    data class Failed(val reason: Failure) : Attempt
}

fun fingerprintOf(certificate: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(certificate).joinToString("") { "%02x".format(it.toInt() and 0xff) }

/** Accepts exactly the certificate of the equipment, whatever signed it, and no other. */
private class PinnedTrust(private val pin: String) : X509TrustManager {
    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        val leaf = chain?.firstOrNull() ?: throw CertificateException("no certificate")
        if (fingerprintOf(leaf.encoded) != pin) throw CertificateException("the certificate is not the one of the equipment")
    }

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?): Unit =
        throw CertificateException("no client certificate is accepted")

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

private fun pin(connection: HttpsURLConnection, pin: String) {
    val context = SSLContext.getInstance("TLS")
    context.init(null, arrayOf(PinnedTrust(pin)), null)
    connection.sslSocketFactory = context.socketFactory
    // The certificate itself is the identity; the address of the equipment is not written in it.
    connection.hostnameVerifier = HostnameVerifier { _, session ->
        session.peerCertificates.firstOrNull()?.let { fingerprintOf(it.encoded) == pin } == true
    }
}

/** The version, when the body is the health answer of a SYNWAVE-SERVER that says it is well; null otherwise. */
fun versionOfHealth(body: String): String? = try {
    val json = JSONObject(body)
    val version = json.optString("version")
    version.takeIf { json.optString("service") == "SYNWAVE-SERVER" && json.optString("status") == "ok" && it.length in 1..32 }
} catch (_: JSONException) {
    null
}

/**
 * Asks the health route of one endpoint, and with a [token] also reads the transmitter. The health route gets no token,
 * and no order is ever sent. [open] lets the caller choose the network; it returns null when there is no network for that path.
 */
fun probe(endpoint: Endpoint, token: String = "", open: (Path, URL) -> URLConnection?): Attempt {
    var connection: HttpsURLConnection? = null
    return try {
        val opened = open(endpoint.path, URL(endpoint.address.url("/api/health")))
            ?: return Attempt.Failed(Failure.NO_WIFI)
        val https = opened as? HttpsURLConnection ?: return Attempt.Failed(Failure.UNREACHABLE)
        connection = https
        https.connectTimeout = TIMEOUT_MS
        https.readTimeout = TIMEOUT_MS
        https.instanceFollowRedirects = false
        https.useCaches = false
        endpoint.fingerprint?.let { pin(https, it) }
        if (https.responseCode != 200) return Attempt.Failed(Failure.NOT_SYNWAVE)
        versionOfHealth(bodyOf(https, ANSWER_MAX))
            ?.let { Attempt.Ok(Answer(endpoint.path, it, readMute(endpoint, token, open))) }
            ?: Attempt.Failed(Failure.NOT_SYNWAVE)
    } catch (_: SSLException) {
        Attempt.Failed(Failure.CERTIFICATE)
    } catch (_: IOException) {
        Attempt.Failed(Failure.UNREACHABLE)
    } catch (_: SecurityException) {
        Attempt.Failed(Failure.UNREACHABLE)
    } finally {
        connection?.disconnect()
    }
}

private fun bodyOf(connection: HttpsURLConnection, limit: Int): String {
    val buffer = ByteArray(limit)
    var length = 0
    connection.inputStream.use { input ->
        while (length < buffer.size) {
            val read = input.read(buffer, length, buffer.size - length)
            if (read < 0) break
            length += read
        }
    }
    return String(buffer, 0, length, Charsets.UTF_8)
}

/** The request to mute, read with the same certificate check as the health route. A failure here is never good news. */
private fun readMute(endpoint: Endpoint, token: String, open: (Path, URL) -> URLConnection?): Mute {
    if (token.isEmpty()) return Mute.NO_TOKEN
    if (!isToken(token)) return Mute.REFUSED
    var connection: HttpsURLConnection? = null
    return try {
        val https = open(endpoint.path, URL(endpoint.address.url("/api/v1/transmitter"))) as? HttpsURLConnection ?: return Mute.UNKNOWN
        connection = https
        https.connectTimeout = TIMEOUT_MS
        https.readTimeout = TIMEOUT_MS
        https.instanceFollowRedirects = false
        https.useCaches = false
        endpoint.fingerprint?.let { pin(https, it) }
        https.setRequestProperty("Authorization", "Bearer $token")
        when (https.responseCode) {
            200 -> muteOfTransmitter(bodyOf(https, TRANSMITTER_MAX))
            401, 403 -> Mute.REFUSED
            else -> Mute.UNKNOWN
        }
    } catch (_: IOException) {
        Mute.UNKNOWN
    } catch (_: SecurityException) {
        Mute.UNKNOWN
    } finally {
        connection?.disconnect()
    }
}

/**
 * Tries the endpoints in order and returns the first answer. With no answer, a certificate that is not the
 * expected one is reported before anything else. Null when there is nothing to try.
 */
fun probeAll(places: List<Endpoint>, attempt: (Endpoint) -> Attempt): Attempt? {
    val failures = mutableListOf<Failure>()
    for (place in places) {
        when (val result = attempt(place)) {
            is Attempt.Ok -> return result
            is Attempt.Failed -> failures.add(result.reason)
        }
    }
    val reason = if (Failure.CERTIFICATE in failures) Failure.CERTIFICATE else failures.firstOrNull() ?: return null
    return Attempt.Failed(reason)
}
