// =============================================================================
// SYNWAVE - AppLockTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.AppFeatures
import es.electrohobby3d.synwave.model.AuthResult
import es.electrohobby3d.synwave.model.DeviceAuth
import es.electrohobby3d.synwave.model.Feature
import es.electrohobby3d.synwave.model.LockAvailability
import es.electrohobby3d.synwave.model.LockGate
import es.electrohobby3d.synwave.model.LockPolicy
import es.electrohobby3d.synwave.model.LockSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private class LockStore : KeyValueStore {
    val values = mutableMapOf<String, String>()
    override fun get(key: String): String? = values[key]
    override fun put(key: String, value: String) {
        values[key] = value
    }

    override fun remove(key: String) {
        values.remove(key)
    }
}

private class Phone(var has: LockAvailability, var answer: AuthResult) : DeviceAuth {
    var asked = 0
    override fun availability() = has
    override suspend fun authenticate(title: String, subtitle: String): AuthResult {
        asked++
        return answer
    }
}

class AppLockTest {
    private var now = 0L
    private val settings = LockSettings(LockStore())
    private val phone = Phone(LockAvailability.Biometric, AuthResult.Success)
    private val policy = LockPolicy(settings, phone::availability) { now }
    private val gate = LockGate(policy, settings, phone)

    @Test
    fun everythingIsOffAtTheFactory() = runBlocking {
        assertFalse(settings.openApp)
        assertFalse(settings.sensitive)
        assertFalse(policy.openRequired())
        assertTrue(gate.allow("t", "s"))
        assertEquals(0, phone.asked)
    }

    @Test
    fun aPhoneWithoutALockIsNeverShutOut() = runBlocking {
        settings.openApp = true
        settings.sensitive = true
        phone.has = LockAvailability.None
        assertFalse(policy.openRequired())
        assertTrue(gate.allow("t", "s"))
    }

    @Test
    fun aRefusedOrUnavailableQuestionStopsAnOrderOnALockedPhone() = runBlocking {
        settings.sensitive = true
        phone.answer = AuthResult.Cancelled
        assertFalse(gate.allow("t", "s"))
        phone.answer = AuthResult.Unavailable
        assertFalse(gate.allow("t", "s"))
    }

    @Test
    fun oneUnlockingCountsForItsTime() = runBlocking {
        settings.sensitive = true
        settings.graceSeconds = 30
        assertTrue(gate.allow("t", "s"))
        now = 29_000
        assertTrue(gate.allow("t", "s"))
        assertEquals(1, phone.asked)
        now = 30_000
        assertTrue(gate.allow("t", "s"))
        assertEquals(2, phone.asked)
    }

    @Test
    fun comingBackLocksAgainOnlyAfterTheTime() {
        settings.openApp = true
        settings.graceSeconds = 30
        policy.left()
        now = 10_000
        assertFalse(policy.returned())
        policy.left()
        now = 50_000
        assertTrue(policy.returned())
        policy.prompting = true
        policy.left()
        now = 500_000
        assertFalse(policy.returned())
    }

    @Test
    fun theLockOfTheApplicationCountsTheTimeThePhoneSleeps() {
        // A clock that stops while the phone sleeps would open the application, hours later, without asking.
        val activity = File("src/main/java/es/electrohobby3d/synwave/SynwaveActivity.kt").readText()
        assertTrue(activity.contains("LockAvailability.None }, SystemClock::elapsedRealtime)"))
    }

    @Test
    fun aGraceTimeThatIsNotOfferedIsTheUsualOne() {
        settings.graceSeconds = 7
        assertEquals(LockSettings.DEFAULT_GRACE, settings.graceSeconds)
    }

    @Test
    fun everySectionIsShownUntilItIsSwitchedOffAndStaysSo() {
        val store = LockStore()
        val features = AppFeatures(store)
        Feature.entries.forEach { assertEquals(it.shipped, features.on(it)) }
        features.set(Feature.entries.first(), false)
        assertFalse(AppFeatures(store).on(Feature.entries.first()))
    }
}
