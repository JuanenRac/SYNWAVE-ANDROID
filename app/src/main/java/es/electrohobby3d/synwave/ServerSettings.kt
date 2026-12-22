// =============================================================================
// SYNWAVE - ServerSettings.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import java.net.URI
import java.net.URISyntaxException

/** The two ways from the phone to the server. */
enum class Path { ETHERNET, SCREEN_WIFI }

/** Which way to use; AUTO tries the equipment network first and then the Wi-Fi of the wall screen. */
enum class PathChoice { AUTO, ETHERNET, SCREEN_WIFI }

const val HTTPS_PORT = 443

data class Address(val host: String, val port: Int) {
    fun url(route: String): String = "https://$host:$port$route"
}

/**
 * An address as typed: `host`, `host:port` or `https://host:port`; IPv6 goes in brackets. Only HTTPS: a path,
 * a user, a query or another scheme is refused. Null when the text is not such an address.
 */
fun parseAddress(text: String): Address? {
    val typed = text.trim()
    if (typed.isEmpty() || typed.any { it.isWhitespace() }) return null
    val uri = try {
        URI(if ("://" in typed) typed else "https://$typed")
    } catch (_: URISyntaxException) {
        return null
    }
    val host = uri.host ?: return null
    val plainPath = uri.rawPath.isNullOrEmpty() || uri.rawPath == "/"
    if (!"https".equals(uri.scheme, ignoreCase = true) || uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null || !plainPath) {
        return null
    }
    // URI reports -1 for "no port", also for "host:" which was not finished.
    if (uri.port == -1 && uri.rawAuthority.endsWith(":")) return null
    val port = if (uri.port == -1) HTTPS_PORT else uri.port
    return if (port in 1..65535) Address(host, port) else null
}

/** The SHA-256 of a certificate as 64 lower-case hexadecimal digits; colons and spaces are accepted. Null when it is not one. */
fun parseFingerprint(text: String): String? {
    val digits = text.filterNot { it == ':' || it.isWhitespace() }.lowercase()
    return digits.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
}

/** Nothing is configured from the factory, so the application connects nowhere until it is told where. */
data class ServerSettings(
    val ethernetAddress: String = "",
    val screenWifiAddress: String = "",
    val fingerprint: String = "",
    val choice: PathChoice = PathChoice.AUTO,
)

data class Endpoint(val path: Path, val address: Address, val fingerprint: String?)

/** The same place for the requests of an account: a session is only ever sent back to the one that gave it. */
fun targetOf(endpoint: Endpoint): Target = Target(endpoint.address.url(""), endpoint.fingerprint, endpoint.path.name)

/**
 * The places to try, in order. A fingerprint that cannot be read leaves none, so a mistake never weakens the check.
 * The Wi-Fi of the screen has no public certificate, so it is only used with a fingerprint.
 */
fun endpoints(settings: ServerSettings): List<Endpoint> {
    val pin = if (settings.fingerprint.isBlank()) null else parseFingerprint(settings.fingerprint) ?: return emptyList()
    return buildList {
        if (settings.choice != PathChoice.SCREEN_WIFI) {
            parseAddress(settings.ethernetAddress)?.let { add(Endpoint(Path.ETHERNET, it, pin)) }
        }
        if (settings.choice != PathChoice.ETHERNET && pin != null) {
            parseAddress(settings.screenWifiAddress)?.let { add(Endpoint(Path.SCREEN_WIFI, it, pin)) }
        }
    }
}
