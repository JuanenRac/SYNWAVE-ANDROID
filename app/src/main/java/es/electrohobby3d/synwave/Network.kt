// =============================================================================
// SYNWAVE - Network.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.URL
import java.net.URLConnection

/**
 * The Wi-Fi of the wall screen has no Internet, and Android would send the traffic over mobile data instead:
 * that path is opened on the Wi-Fi network itself. The equipment network uses the default one, so a VPN works.
 */
fun openOn(context: Context, path: Path, url: URL): URLConnection? {
    if (path == Path.ETHERNET) return url.openConnection()
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
    @Suppress("DEPRECATION")
    val wifi = manager.allNetworks.firstOrNull {
        manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }
    return wifi?.openConnection(url)
}
