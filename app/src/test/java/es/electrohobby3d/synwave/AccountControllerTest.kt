// =============================================================================
// SYNWAVE - AccountControllerTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Tests of the account, the remembered sign-in and the saved servers.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

private class Memory : KeyValueStore {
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
private class Reversing : SecretBox {
    override fun seal(plain: String) = "sealed:" + plain.reversed()
    override fun open(sealed: String) = if (sealed.startsWith("sealed:")) sealed.removePrefix("sealed:").reversed() else null
}

private val TARGET = Target("https://192.0.2.10:443")

private class Fake(var role: String) : ServerApi {
    var login: Login? = null
    var status = UpdateStatus(true, github = true, upload = true, programs = listOf(Program("server", "0.0.1", false)))
    var answer: Answered<Unit> = Answered.Ok(Unit)

    /** What a first step answers; null is a server that acts on it. */
    var confirmation: String? = null
    val asked = mutableListOf<String>()

    override fun rights(role: String) = if (role == "boss") Right.entries.toSet() else emptySet()
    override fun login(target: Target, user: String, password: String, code: String): Login {
        asked.add("login $code")
        return login ?: Login.Ok(Session(target, "token", user, role, false))
    }
    override fun logout(session: Session) {
        asked.add("logout")
    }
    override fun updates(session: Session): Answered<UpdateStatus> = Answered.Ok(status)
    override fun check(session: Session, component: String): Answered<Checked> {
        asked.add("check $component")
        return Answered.Ok(Checked.UP_TO_DATE)
    }
    override fun install(session: Session, plan: Plan, confirmation: String?) = ordered("install ${plan.id}", confirmation)
    override fun rollback(session: Session, component: String, confirmation: String?) = ordered("rollback $component", confirmation)

    private fun ordered(what: String, given: String?): Answered<String?> {
        asked.add(if (given == null) what else "$what $given")
        return when (val said = answer) {
            is Answered.Ok -> Answered.Ok(if (given == null) confirmation else null)
            is Answered.Expired -> said
            is Answered.Forbidden -> said
            is Answered.Refused -> said
            is Answered.None -> said
        }
    }
    override fun upload(session: Session, upload: Upload) = answer
    override fun backup(session: Session, passphrase: String): Answered<String> = Answered.Ok("{}")
}

class AccountControllerTest {
    private val store = Memory()
    private val vault = CredentialVault(store, Reversing())
    private val now = Executor { it.run() }

    private fun controller(api: Fake) = AccountController(api, vault, now)

    @Test
    fun aSignInIsRememberedOnlyWhenAskedAndNeverInClear() {
        val account = controller(Fake("boss"))
        account.signIn(TARGET, "maria", "a long password", "123456", false)
        assertTrue(store.values.isEmpty())
        account.signOut()
        account.signIn(TARGET, "maria", "a long password", "123456", true)
        assertTrue(store.values.values.none { "a long password" in it || "123456" in it })
        assertEquals("a long password", account.remembered(TARGET)?.password)
        assertNull(account.remembered(Target("https://192.0.2.99:443")))
    }

    @Test
    fun aRefusedSignInKeepsNothing() {
        val api = Fake("boss")
        api.login = Login.CodeRequired
        val account = controller(api)
        account.signIn(TARGET, "maria", "a long password", "", true)
        assertNull(account.session)
        assertEquals(Notice.CODE_REQUIRED, account.notice)
        assertTrue(store.values.isEmpty())
    }

    @Test
    fun whatTheRoleMayNotDoIsNeverAsked() {
        val api = Fake("reader")
        val account = controller(api)
        account.signIn(TARGET, "pedro", "a long password", "", false)
        account.refreshUpdates()
        account.check("server")
        account.rollback("server")
        account.install()
        account.makeBackup("a long passphrase")
        assertEquals(listOf("login "), api.asked)
        assertNull(account.backup)
    }

    @Test
    fun installingNeedsAPlanTheServerOffers() {
        val api = Fake("boss")
        val account = controller(api)
        account.signIn(TARGET, "maria", "a long password", "", false)
        account.refreshUpdates()
        account.install()
        account.rollback("server")
        assertEquals(listOf("login "), api.asked)
        api.status = api.status.copy(plan = Plan("p1", "server", "0.0.2", "0.0.1", true))
        account.refreshUpdates()
        account.install()
        assertEquals("install p1", api.asked.last())
        assertEquals(Notice.STARTED, account.notice)
    }

    @Test
    fun anOrderIsSentAgainOnlyWhenConfirmedAgain() {
        val api = Fake("boss")
        api.confirmation = "c1"
        val account = controller(api)
        account.signIn(TARGET, "maria", "a long password", "", false)
        api.status = api.status.copy(plan = Plan("p1", "server", "0.0.2", "0.0.1", true))
        account.refreshUpdates()
        account.install()
        assertEquals("c1", account.order?.confirmation)
        assertNull(account.notice)
        account.dropOrder()
        account.confirmOrder()
        assertEquals("install p1", api.asked.last())
        account.install()
        account.confirmOrder()
        assertEquals("install p1 c1", api.asked.last())
        assertEquals(Notice.STARTED, account.notice)
        assertNull(account.order)
    }

    @Test
    fun anEndedSessionIsForgotten() {
        val api = Fake("boss")
        val account = controller(api)
        account.signIn(TARGET, "maria", "a long password", "", false)
        api.status = api.status.copy(plan = Plan("p1", "server", "0.0.2", "0.0.1", true))
        account.refreshUpdates()
        api.answer = Answered.Expired
        account.install()
        assertNull(account.session)
        assertNull(account.updates)
        assertEquals(Notice.EXPIRED, account.notice)
    }

    @Test
    fun anAnswerAfterSigningOutIsDropped() {
        val waiting = mutableListOf<Runnable>()
        val account = AccountController(Fake("boss"), vault, { waiting.add(it) })
        account.signIn(TARGET, "maria", "a long password", "", false)
        account.drop()
        waiting.forEach { it.run() }
        assertNull(account.session)
    }

    @Test
    fun endingASessionTellsTheWatchToEraseIt() {
        val revoked = mutableListOf<Long>()
        val gateway = object : WatchGateway {
            override fun watches(): List<Watch> = emptyList()
            override fun send(watch: Watch, message: ByteArray) = false
            override fun revoke(at: Long) {
                revoked.add(at)
            }
        }
        val account = controller(Fake("boss"))
        account.watch = HandoffController(gateway, now, { 7L })
        account.drop()
        assertTrue(revoked.isEmpty())
        account.signIn(TARGET, "maria", "a long password", "", false)
        account.signOut()
        assertEquals(listOf(7L), revoked)
    }

    @Test
    fun aBackupNeedsALongPassphrase() {
        val account = controller(Fake("boss"))
        account.signIn(TARGET, "maria", "a long password", "", false)
        account.makeBackup("short")
        assertNull(account.backup)
        account.makeBackup("a long passphrase")
        assertNotNull(account.backup)
        account.signOut()
        assertNull(account.backup)
    }

    @Test
    fun profilesAreKeptAndTheLastOneIsOnlyEmptied() {
        val book = ProfileBook().update(Profile(" Site ", mapOf("address" to "radio.local"))).add().update(Profile("Lab"))
        val read = ProfileBook.decode(book.encode())!!
        assertEquals(book, read)
        assertEquals("Lab", read.current.name)
        assertEquals("Site", read.remove().current.name)
        assertEquals(ProfileBook(), read.remove().remove())
        assertNull(ProfileBook.decode("nonsense"))
        var full = ProfileBook()
        repeat(20) { full = full.add() }
        assertEquals(PROFILES_MAX, full.profiles.size)
    }

    @Test
    fun packageNamesSayWhichProgramTheyAre() {
        assertEquals("server", componentOfPackage("$SYSTEM_PREFIX-server-1.2.3.tgz", SYSTEM_PREFIX))
        assertEquals("studio", componentOfPackage("$SYSTEM_PREFIX-studio-0.0.2.tgz", SYSTEM_PREFIX))
        assertNull(componentOfPackage("other-server-1.2.3.tgz", SYSTEM_PREFIX))
        assertNull(componentOfPackage("$SYSTEM_PREFIX-server-1.2.3.zip", SYSTEM_PREFIX))
    }
}
