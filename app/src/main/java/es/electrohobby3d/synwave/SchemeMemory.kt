// =============================================================================
// SYNWAVE - SchemeMemory.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*

/**
 * The hosts that have answered over https. Plain http to one of them is refused afterwards: it could be someone else
 * answering. Deleting a saved server forgets its hosts.
 */
class SchemeMemory(private val read: () -> Set<String>, private val write: (Set<String>) -> Unit) {
    @Synchronized
    fun sawHttps(host: String) {
        val known = read()
        if (host.isNotEmpty() && host.lowercase() !in known) write(known + host.lowercase())
    }

    @Synchronized
    fun refusesPlain(host: String): Boolean = host.lowercase() in read()

    @Synchronized
    fun forget(hosts: Set<String>) {
        val gone = hosts.map { it.lowercase() }.toSet()
        if (gone.isNotEmpty()) write(read() - gone)
    }
}

private val IPV4 = Regex("""^(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(\.(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3}$""")

/**
 * Plain http is allowed only to a private network or loopback address. The host must be an IPv4 literal (or "localhost"):
 * a name such as "10.example.com" only starts like a private address and would send the password in the clear. Numbers
 * with a leading zero are refused, because some resolvers read them as octal.
 */
fun isPrivateLanHost(host: String): Boolean {
    if (host == "localhost") return true
    if (!IPV4.matches(host)) return false
    val octets = host.split('.').map { it.toInt() }
    return octets[0] == 127 || octets[0] == 10 || (octets[0] == 192 && octets[1] == 168) || (octets[0] == 172 && octets[1] in 16..31)
}
