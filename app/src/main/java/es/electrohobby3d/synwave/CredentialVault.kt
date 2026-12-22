// =============================================================================
// SYNWAVE - CredentialVault.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The optional remembered sign-in, sealed with a key of the phone.
// "Remember me": off by default. The user and the password are sealed with a key made inside the Android Keystore,
// which cannot be taken out of the phone, and are kept for one server each. Never written without being sealed.
package es.electrohobby3d.synwave

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Seals and opens a text; what is sealed can only be opened by the same box. */
interface SecretBox {
    fun seal(plain: String): String

    /** The text, or null when it was not sealed by this box. */
    fun open(sealed: String): String?
}

/** The few places the vault writes. */
interface KeyValueStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
}

class PreferencesStore(private val preferences: SharedPreferences) : KeyValueStore {
    override fun get(key: String): String? = preferences.getString(key, null)
    override fun put(key: String, value: String) = preferences.edit().putString(key, value).apply()
    override fun remove(key: String) = preferences.edit().remove(key).apply()
}

/** AES-GCM with a key of the Android Keystore, made the first time it is needed. */
class KeystoreBox(private val alias: String) : SecretBox {
    @Synchronized
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
        )
        return generator.generateKey()
    }

    override fun seal(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + sealed, Base64.NO_WRAP)
    }

    override fun open(sealed: String): String? = runCatching {
        val bytes = Base64.decode(sealed, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12)) }
        String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
    }.getOrNull()
}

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
