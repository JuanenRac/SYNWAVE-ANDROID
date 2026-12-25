// =============================================================================
// SYNWAVE - AppLock.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The optional lock of the application with the lock of the phone (fingerprint, face, PIN, pattern or password): when it is
// asked. Everything is off until the person turns it on. A phone with no lock is never shut out, and the locked screen always
// offers the way out of signing in again with the password. No Android here, so the rules are tested without a phone.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.KeyValueStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the phone can ask: a fingerprint or face (with the phone's PIN as the way out), its PIN, pattern or password alone, or nothing. */
enum class LockAvailability { Biometric, DeviceCredential, None }

sealed interface AuthResult {
    data object Success : AuthResult

    /** The person closed the question. */
    data object Cancelled : AuthResult

    /** The phone cannot ask: no lock, nothing enrolled, no hardware. */
    data object Unavailable : AuthResult

    /** A refusal that is not a choice: too many wrong tries, a lock-out. */
    data class Failed(val reason: String) : AuthResult
}

/** The question of the phone, behind an interface. */
interface DeviceAuth {
    fun availability(): LockAvailability
    suspend fun authenticate(title: String, subtitle: String): AuthResult
}

/** What the person chose, kept on the phone. Both locks are off at the factory. */
class LockSettings(private val store: KeyValueStore) {
    /** Ask before opening the application. */
    var openApp: Boolean
        get() = store.get(OPEN) == "1"
        set(on) = store.put(OPEN, if (on) "1" else "0")

    /** Ask before the orders that change something. */
    var sensitive: Boolean
        get() = store.get(SENSITIVE) == "1"
        set(on) = store.put(SENSITIVE, if (on) "1" else "0")

    /** For how long one unlocking counts, in seconds: 0 asks every time. */
    var graceSeconds: Int
        get() = store.get(GRACE)?.toIntOrNull()?.takeIf { it in GRACE_CHOICES } ?: DEFAULT_GRACE
        set(seconds) = store.put(GRACE, (if (seconds in GRACE_CHOICES) seconds else DEFAULT_GRACE).toString())

    companion object {
        val GRACE_CHOICES = listOf(0, 30, 120, 300)
        const val DEFAULT_GRACE = 30
        private const val OPEN = "lock_open"
        private const val SENSITIVE = "lock_sensitive"
        private const val GRACE = "lock_grace"
    }
}

/** When the lock is asked for, with the clock and the answer of the phone given from outside. */
class LockPolicy(
    private val settings: LockSettings,
    private val availability: () -> LockAvailability,
    /** Milliseconds that also count while the phone sleeps: the application gives `SystemClock::elapsedRealtime`. */
    private val clock: () -> Long,
) {
    private var lastAuthAt: Long? = null
    private var leftAt: Long? = null

    /** True while the question of the phone is on screen: leaving the application for it is not leaving it. */
    @Volatile
    var prompting: Boolean = false

    /** A phone with no lock at all is never shut out. */
    fun hasLock(): Boolean = availability() != LockAvailability.None

    fun openRequired(): Boolean = settings.openApp && hasLock()

    fun sensitiveRequired(): Boolean = settings.sensitive && hasLock()

    /** The last unlocking still counts. */
    fun fresh(): Boolean {
        val at = lastAuthAt ?: return false
        val grace = settings.graceSeconds
        return grace > 0 && clock() - at < grace * 1000L
    }

    fun unlocked() {
        lastAuthAt = clock()
    }

    /** The application went out of sight. */
    fun left() {
        if (!prompting) leftAt = clock()
    }

    /** The application is back: true when it must be locked again. */
    fun returned(): Boolean {
        if (prompting) return false
        val at = leftAt ?: return false
        leftAt = null
        return openRequired() && clock() - at >= settings.graceSeconds * 1000L
    }
}

/** Puts the question of the phone in front of the orders and of the opening of the application. */
class LockGate(val policy: LockPolicy, val settings: LockSettings, private val auth: DeviceAuth) {
    private val one = Mutex() // two orders at once ask once

    fun availability(): LockAvailability = auth.availability()

    /** True when a sensitive order may go on. */
    suspend fun allow(title: String, subtitle: String): Boolean = one.withLock {
        if (!policy.sensitiveRequired() || policy.fresh()) return@withLock true
        ask(title, subtitle) == AuthResult.Success
    }

    /** The question itself, to open the application or to change the lock. */
    suspend fun confirm(title: String, subtitle: String): AuthResult = one.withLock { ask(title, subtitle) }

    private suspend fun ask(title: String, subtitle: String): AuthResult {
        policy.prompting = true
        val answered = try {
            auth.authenticate(title, subtitle)
        } finally {
            policy.prompting = false
        }
        // Unavailable lets through only a phone with no lock at all; a sensor that failed on a phone that has one is a refusal to try again.
        val result = if (answered == AuthResult.Unavailable && policy.hasLock()) AuthResult.Failed("") else answered
        if (result == AuthResult.Success || result == AuthResult.Unavailable) policy.unlocked()
        return result
    }
}
