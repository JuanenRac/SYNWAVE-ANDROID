// =============================================================================
// SYNWAVE - SessionTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The session kept between two openings of the application.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

private class Kept : KeyValueStore {
    val values = mutableMapOf<String, String>()
    override fun get(key: String) = values[key]
    override fun put(key: String, value: String) {
        values[key] = value
    }
    override fun remove(key: String) {
        values.remove(key)
    }
}

/** Not real cryptography: enough to tell that nothing is written without going through the box. */
private class Turned : SecretBox {
    override fun seal(plain: String) = "sealed:" + plain.reversed()
    override fun open(sealed: String) = if (sealed.startsWith("sealed:")) sealed.removePrefix("sealed:").reversed() else null
}

private val PLACE = Target("https://192.0.2.20:8471", "ab".repeat(32))

private class Server : ServerApi {
    var resumed: (Session) -> Answered<Session> = { Answered.Ok(it.copy(role = "engineer")) }
    var out = 0
    override fun rights(role: String) = emptySet<Right>()
    override fun login(target: Target, user: String, password: String, code: String): Login = Login.Ok(Session(target, "token-1", user, "operator", true))
    override fun logout(session: Session) {
        out++
    }
    override fun resume(session: Session) = resumed(session)
    override fun updates(session: Session): Answered<UpdateStatus> = Answered.Expired
    override fun check(session: Session, component: String): Answered<Checked> = Answered.Expired
    override fun install(session: Session, plan: Plan, confirmation: String?): Answered<String?> = Answered.Expired
    override fun rollback(session: Session, component: String, confirmation: String?): Answered<String?> = Answered.Expired
    override fun upload(session: Session, upload: Upload): Answered<Unit> = Answered.Expired
    override fun backup(session: Session, passphrase: String): Answered<String> = Answered.Expired
}

class SessionTest {
    private val store = Kept()
    private val sessions = SessionVault(store, Turned())
    private val server = Server()
    private val now = Executor { it.run() }

    private fun account() = AccountController(server, CredentialVault(Kept(), Turned()), now, sessions)

    private fun signedIn() = account().also { it.signIn(PLACE, "ana", "a long password", "", false) }

    @Test
    fun theSessionIsKeptSealedAndNeverThePassword() {
        signedIn()
        val written = store.values.values.single()
        assertTrue(written.startsWith("sealed:"))
        assertFalse(written.contains("token-1"))
        assertFalse(written.reversed().contains("a long password"))
    }

    @Test
    fun theNextOpeningTakesItUpWithTheRoleTheServerSaysNow() {
        signedIn()
        val next = account()
        next.restore(listOf(PLACE))
        assertEquals("ana", next.session?.name)
        assertEquals("engineer", next.session?.role)
        assertFalse(next.restoring)
    }

    @Test
    fun anotherCertificateIsNotGivenTheToken() {
        signedIn()
        assertNull(sessions.load(PLACE.copy(pin = "cd".repeat(32))))
        assertNull(sessions.load(PLACE.copy(pin = null)))
    }

    @Test
    fun aRefusedSessionIsForgotten() {
        signedIn()
        server.resumed = { Answered.Expired }
        val next = account()
        next.restore(listOf(PLACE))
        assertNull(next.session)
        assertEquals(Notice.EXPIRED, next.notice)
        assertTrue(store.values.isEmpty())
    }

    @Test
    fun aServerOutOfReachLeavesTheSessionInPlace() {
        signedIn()
        server.resumed = { Answered.None(Lost.UNREACHABLE) }
        val next = account()
        next.restore(listOf(PLACE))
        assertEquals("token-1", next.session?.token)
        assertEquals(1, store.values.size)
    }

    @Test
    fun aCertificateThatIsNotTheExpectedOneSignsNobodyIn() {
        signedIn()
        server.resumed = { Answered.None(Lost.CERTIFICATE) }
        val next = account()
        next.restore(listOf(PLACE))
        assertNull(next.session)
        assertEquals(Notice.CERTIFICATE, next.notice)
    }

    @Test
    fun signingOutAndAnEndedSessionForgetIt() {
        signedIn().signOut()
        assertTrue(store.values.isEmpty())
        assertEquals(1, server.out)
        val account = signedIn()
        account.expire()
        assertNull(account.session)
        assertEquals(Notice.EXPIRED, account.notice)
        assertTrue(store.values.isEmpty())
    }

    @Test
    fun changingServerLeavesTheSessionForTheNextTime() {
        val account = signedIn()
        account.drop()
        assertNull(account.session)
        assertEquals(1, store.values.size)
    }
}
