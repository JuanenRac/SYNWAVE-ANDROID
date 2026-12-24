// =============================================================================
// SYNWAVE - SessionVault.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The session kept between two openings of the application, sealed with a key of the phone.
// Only the token the server gave is kept, never the password, one for each server and tied to the certificate it came with.
// It is forgotten on signing out and as soon as the server no longer takes it.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.network.Target
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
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

class SessionVault(private val store: KeyValueStore, private val box: SecretBox) {
    /** A phone whose key store fails keeps nothing. */
    fun save(session: Session) {
        val target = session.target
        val fields = listOf(target.base, target.pin.orEmpty(), session.name, session.role, session.twoFactor.toString(), session.token)
        // The fields are joined by line breaks: a value with one cannot be kept faithfully.
        if (session.token.isBlank() || fields.any { '\n' in it }) return
        runCatching { box.seal(fields.joinToString("\n")) }.onSuccess { store.put(keyOf(target.base), it) }
    }

    /**
     * The session kept for [target]. One made with another certificate is not given to this one; what cannot be read is
     * dropped.
     */
    fun load(target: Target): Session? {
        val sealed = store.get(keyOf(target.base)) ?: return null
        val parts = box.open(sealed)?.split("\n")
        if (parts == null || parts.size != 6 || parts[0] != target.base) {
            store.remove(keyOf(target.base))
            return null
        }
        if (parts[1] != target.pin.orEmpty()) return null
        return Session(target, parts[5], parts[2], parts[3], parts[4].toBoolean())
    }

    fun forget(base: String) = store.remove(keyOf(base))

    private fun keyOf(base: String) = "session|$base"
}
