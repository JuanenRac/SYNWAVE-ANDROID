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

/** What the server answered and over which path. */
data class Answer(val path: Path, val version: String)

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
 * Asks the health route of one endpoint. It sends no token and no order. [open] lets the caller choose the
 * network; it returns null when there is no network for that path.
 */
fun probe(endpoint: Endpoint, open: (Path, URL) -> URLConnection?): Attempt {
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
        val buffer = ByteArray(ANSWER_MAX)
        var length = 0
        https.inputStream.use { input ->
            while (length < buffer.size) {
                val read = input.read(buffer, length, buffer.size - length)
                if (read < 0) break
                length += read
            }
        }
        versionOfHealth(String(buffer, 0, length, Charsets.UTF_8))
            ?.let { Attempt.Ok(Answer(endpoint.path, it)) }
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
