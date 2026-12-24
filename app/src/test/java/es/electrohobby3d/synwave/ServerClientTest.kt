// =============================================================================
// SYNWAVE - ServerClientTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import kotlin.concurrent.thread

/** A real TLS server on this computer with a certificate made for the run and signed by nobody else. */
class ServerClientTest {
    companion object {
        private const val PASSWORD = "only-for-this-test"
        private const val HEALTH = """{"service":"SYNWAVE-SERVER","version":"0.0.1","status":"ok","transmit":"inhibited"}"""
        private lateinit var folder: File
        private lateinit var server: SSLServerSocket
        private lateinit var pin: String

        @Volatile
        private var body = HEALTH

        @Volatile
        private var transmitter = """{"status":"ok","data":{"rf_condition":"MUTED","mute_request":{"status":"CONFIRMED"}}}"""

        @Volatile
        private var tokenLeaked = false

        @BeforeClass
        @JvmStatic
        fun start() {
            folder = Files.createTempDirectory("synwave-tls").toFile()
            val store = File(folder, "server.p12")
            val keytool = File(System.getProperty("java.home"), "bin/keytool").path
            val made = ProcessBuilder(
                keytool, "-genkeypair", "-keystore", store.path, "-storetype", "PKCS12", "-storepass", PASSWORD,
                "-alias", "server", "-keyalg", "RSA", "-keysize", "2048", "-validity", "2", "-dname", "CN=synwave-test",
            ).inheritIO().start().waitFor()
            check(made == 0) { "keytool failed" }
            val keys = KeyStore.getInstance("PKCS12")
            store.inputStream().use { keys.load(it, PASSWORD.toCharArray()) }
            pin = fingerprintOf(keys.getCertificate("server").encoded)
            val managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            managers.init(keys, PASSWORD.toCharArray())
            val context = SSLContext.getInstance("TLS")
            context.init(managers.keyManagers, null, null)
            server = context.serverSocketFactory.createServerSocket(0) as SSLServerSocket
            thread(isDaemon = true) {
                while (!server.isClosed) {
                    try {
                        server.accept().use { socket ->
                            val reader = socket.getInputStream().bufferedReader()
                            val request = reader.readLine().orEmpty()
                            val headers = generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                            val transmitterRoute = "/api/v1/transmitter" in request
                            if (headers.any { it.startsWith("Authorization:", ignoreCase = true) } && !transmitterRoute) tokenLeaked = true
                            val bytes = (if (transmitterRoute) transmitter else body).toByteArray()
                            val head = "HTTP/1.1 200 OK\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                            socket.getOutputStream().apply {
                                write(head.toByteArray())
                                write(bytes)
                                flush()
                            }
                        }
                    } catch (_: IOException) {
                        // A client that refused the certificate, or the end of the run.
                    }
                }
            }
        }

        @AfterClass
        @JvmStatic
        fun stop() {
            server.close()
            folder.deleteRecursively()
        }
    }

    private fun ask(fingerprint: String?, path: Path = Path.ETHERNET): Attempt {
        body = HEALTH
        return probe(Endpoint(path, Address("127.0.0.1", server.localPort), fingerprint)) { _, url -> url.openConnection() }
    }

    @Test
    fun theCertificateOfTheEquipmentIsAccepted() {
        assertEquals(Attempt.Ok(Answer(Path.SCREEN_WIFI, "0.0.1")), ask(pin, Path.SCREEN_WIFI))
    }

    @Test
    fun anotherCertificateIsRefused() {
        assertEquals(Attempt.Failed(Failure.CERTIFICATE), ask("00".repeat(32)))
    }

    @Test
    fun withoutAFingerprintASelfSignedCertificateIsRefused() {
        assertEquals(Attempt.Failed(Failure.CERTIFICATE), ask(null))
    }

    @Test
    fun aServerThatIsNotSynwaveIsNotAConnection() {
        val result = probe(Endpoint(Path.ETHERNET, Address("127.0.0.1", server.localPort), pin)) { _, url ->
            body = """{"service":"OTHER","version":"1","status":"ok"}"""
            url.openConnection()
        }
        assertEquals(Attempt.Failed(Failure.NOT_SYNWAVE), result)
    }

    @Test
    fun noNetworkForThePath() {
        val place = Endpoint(Path.SCREEN_WIFI, Address("127.0.0.1", server.localPort), pin)
        assertEquals(Attempt.Failed(Failure.NO_WIFI), probe(place) { _, _ -> null })
    }

    @Test
    fun withATokenTheMuteStateIsReadAndTheHealthRouteNeverGetsIt() {
        body = HEALTH
        val place = Endpoint(Path.ETHERNET, Address("127.0.0.1", server.localPort), pin)
        val result = probe(place, "a-token") { _, url -> url.openConnection() }
        assertEquals(Attempt.Ok(Answer(Path.ETHERNET, "0.0.1", Mute.CONFIRMED)), result)
        assertFalse(tokenLeaked)
    }

    @Test
    fun healthAnswers() {
        assertEquals("0.0.1", versionOfHealth(HEALTH))
        assertNull(versionOfHealth("<html></html>"))
        assertNull(versionOfHealth("""{"service":"SYNWAVE-SERVER","version":"0.0.1","status":"failed"}"""))
        assertNull(versionOfHealth("""{"service":"SYNWAVE-SERVER","status":"ok"}"""))
    }

    @Test
    fun theSecondPathIsTriedAndAWrongCertificateIsNotHidden() {
        val places = listOf(Path.ETHERNET, Path.SCREEN_WIFI).map { Endpoint(it, Address("192.0.2.1", 1), null) }
        val second = Attempt.Ok(Answer(Path.SCREEN_WIFI, "0.0.1"))
        assertEquals(second, probeAll(places) { if (it.path == Path.ETHERNET) Attempt.Failed(Failure.UNREACHABLE) else second })
        assertEquals(
            Attempt.Failed(Failure.CERTIFICATE),
            probeAll(places) { Attempt.Failed(if (it.path == Path.ETHERNET) Failure.UNREACHABLE else Failure.CERTIFICATE) },
        )
        assertNull(probeAll(emptyList()) { second })
    }
}
