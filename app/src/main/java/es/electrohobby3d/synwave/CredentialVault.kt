// =============================================================================
// SYNWAVE - CredentialVault.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The optional remembered sign-in, sealed with a key of the phone.
// "Remember me": off by default. The user and the password are sealed with a key made inside the Android Keystore,
// which cannot be taken out of the phone, and are kept for one server each. Never written without being sealed.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*

data class StoredCredentials(val origin: String, val username: String, val password: String)

class CredentialVault(private val store: KeyValueStore, private val box: SecretBox) {
    /** A blank user or password keeps nothing. A phone whose key store fails keeps nothing either. */
    fun save(origin: String, username: String, password: String) {
        if (origin.isBlank() || username.isBlank() || password.isBlank()) return
        // The fields are joined by line breaks: a value with one cannot be kept faithfully.
        if ('\n' in origin || '\n' in username) return
        runCatching { box.seal("$origin\n$username\n$password") }.onSuccess { store.put(keyOf(origin), it) }
    }

    /** The sign-in kept for [origin]; what cannot be read is dropped. */
    fun load(origin: String): StoredCredentials? {
        val sealed = store.get(keyOf(origin)) ?: return null
        val parts = box.open(sealed)?.split("\n", limit = 3)
        if (parts == null || parts.size != 3 || parts[0] != origin) {
            store.remove(keyOf(origin))
            return null
        }
        return StoredCredentials(parts[0], parts[1], parts[2])
    }

    fun forget(origin: String) = store.remove(keyOf(origin))

    private fun keyOf(origin: String) = "credentials|$origin"
}
