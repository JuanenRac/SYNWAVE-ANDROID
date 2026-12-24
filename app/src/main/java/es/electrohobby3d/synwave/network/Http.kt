// =============================================================================
// SYNWAVE - Http.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Requests over HTTPS with the certificate of the equipment, when one is given. Plain http goes only to a private address.
package es.electrohobby3d.synwave.network

import es.electrohobby3d.synwave.*
import es.electrohobby3d.synwave.model.*
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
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

/** Where a request goes: `https://host:port`, the certificate expected there and, where there is more than one, the network. */
data class Target(val base: String, val pin: String? = null, val network: String = "")

/** Opens a connection on the network of the target; null when the phone has no such network. */
typealias Opener = (Target, URL) -> URLConnection?

/** Why there is no answer. */
enum class Lost { UNREACHABLE, CERTIFICATE, NO_NETWORK, TOO_LARGE, DOWNGRADE }

sealed interface Reply {
    data class Got(val status: Int, val body: String) : Reply

    data class None(val reason: Lost) : Reply
}

/** The body of a request. [length] is known beforehand, so a large file is sent as it is read. */
class Payload(val type: String, val length: Long, val stream: () -> InputStream) {
    companion object {
        fun json(text: String): Payload {
            val bytes = text.toByteArray()
            return Payload(JSON_TYPE, bytes.size.toLong()) { bytes.inputStream() }
        }
    }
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

internal fun pin(connection: HttpsURLConnection, pin: String) {
    val context = SSLContext.getInstance("TLS")
    context.init(null, arrayOf(PinnedTrust(pin)), null)
    connection.sslSocketFactory = context.socketFactory
    // The certificate itself is the identity; the address of the equipment is not written in it.
    connection.hostnameVerifier = HostnameVerifier { _, session ->
        session.peerCertificates.firstOrNull()?.let { fingerprintOf(it.encoded) == pin } == true
    }
}

private const val CONNECT_MS = 4_000
private const val JSON_TYPE = "application/json"

/** One request. No redirect is followed, so a secret never goes anywhere but to the address it was meant for. */
class Http(private val memory: SchemeMemory? = null, private val open: Opener) {
    fun send(
        target: Target,
        method: String,
        route: String,
        bearer: String? = null,
        payload: Payload? = null,
        headers: Map<String, String> = emptyMap(),
        limit: Int = 65_536,
        readMs: Int = 15_000,
    ): Reply {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(target.base + route)
            val secure = url.protocol == "https"
            if (!secure) {
                if (target.pin != null || !isPrivateLanHost(url.host)) return Reply.None(Lost.CERTIFICATE)
                if (memory?.refusesPlain(url.host) == true) return Reply.None(Lost.DOWNGRADE)
            }
            val opened = open(target, url) ?: return Reply.None(Lost.NO_NETWORK)
            val https = opened as? HttpURLConnection ?: return Reply.None(Lost.UNREACHABLE)
            if (secure && https !is HttpsURLConnection) return Reply.None(Lost.UNREACHABLE)
            connection = https
            https.connectTimeout = CONNECT_MS
            https.readTimeout = readMs
            https.instanceFollowRedirects = false
            https.useCaches = false
            if (https is HttpsURLConnection) target.pin?.let { pin(https, it) }
            https.requestMethod = method
            if (bearer != null) https.setRequestProperty("Authorization", "Bearer $bearer")
            headers.forEach { (name, value) -> https.setRequestProperty(name, value) }
            if (payload != null) {
                https.doOutput = true
                https.setRequestProperty("Content-Type", payload.type)
                // A file is sent as it is read. A short body is not: a refusal of it then still carries its reason.
                if (payload.type != JSON_TYPE) https.setFixedLengthStreamingMode(payload.length)
                payload.stream().use { input -> https.outputStream.use { input.copyTo(it) } }
            }
            val status = https.responseCode
            if (secure) memory?.sawHttps(url.host)
            val body = (if (status < 400) https.inputStream else https.errorStream)?.use { readUpTo(it, limit) } ?: ""
            if (body == null) Reply.None(Lost.TOO_LARGE) else Reply.Got(status, body)
        } catch (_: SSLException) {
            Reply.None(Lost.CERTIFICATE)
        } catch (_: IOException) {
            Reply.None(Lost.UNREACHABLE)
        } catch (_: SecurityException) {
            Reply.None(Lost.UNREACHABLE)
        } catch (_: IllegalArgumentException) {
            // A value that cannot travel in a header.
            Reply.None(Lost.UNREACHABLE)
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * A GET whose answer is read as it arrives, with no end of its own: [consume] is called only for a 200, and the reply that
     * comes back says how it ended. The same rules as [send] decide where the bearer may go.
     */
    fun stream(target: Target, route: String, bearer: String, consume: (InputStream) -> Unit): Reply {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(target.base + route)
            val secure = url.protocol == "https"
            if (!secure) {
                if (target.pin != null || !isPrivateLanHost(url.host)) return Reply.None(Lost.CERTIFICATE)
                if (memory?.refusesPlain(url.host) == true) return Reply.None(Lost.DOWNGRADE)
            }
            val opened = open(target, url) ?: return Reply.None(Lost.NO_NETWORK)
            val https = opened as? HttpURLConnection ?: return Reply.None(Lost.UNREACHABLE)
            if (secure && https !is HttpsURLConnection) return Reply.None(Lost.UNREACHABLE)
            connection = https
            https.connectTimeout = CONNECT_MS
            https.readTimeout = 15_000
            https.instanceFollowRedirects = false
            https.useCaches = false
            if (https is HttpsURLConnection) target.pin?.let { pin(https, it) }
            https.setRequestProperty("Authorization", "Bearer $bearer")
            val status = https.responseCode
            if (secure) memory?.sawHttps(url.host)
            if (status == 200) https.inputStream.use(consume)
            Reply.Got(status, "")
        } catch (_: SSLException) {
            Reply.None(Lost.CERTIFICATE)
        } catch (_: IOException) {
            Reply.None(Lost.UNREACHABLE)
        } catch (_: SecurityException) {
            Reply.None(Lost.UNREACHABLE)
        } catch (_: IllegalArgumentException) {
            Reply.None(Lost.UNREACHABLE)
        } finally {
            connection?.disconnect()
        }
    }

    /** The text, or null when it is longer than [limit]: half a file is not a file. */
    private fun readUpTo(input: InputStream, limit: Int): String? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return out.toString("UTF-8")
            if (out.size() + read > limit) return null
            out.write(buffer, 0, read)
        }
    }
}
