// =============================================================================
// SYNWAVE - AccountController.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The account of this run of the application.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.Executor

/** What the last action ended in. [detail] is the short reason the server gave, when it gave one. */
enum class Notice {
    CODE_REQUIRED, WRONG_LOGIN, TOO_MANY, NO_ACCOUNTS, UNEXPECTED, EXPIRED, FORBIDDEN, REFUSED, UNREACHABLE, CERTIFICATE, NO_NETWORK, TOO_LARGE,
    UP_TO_DATE, PLAN_READY, STARTED, DOWNGRADE, DONE, NOT_OFFERED,
}

/**
 * The account of this run of the application and what it asks of the server. Of it only the session is kept, and the
 * sign-in when the person asked, both sealed. An answer that arrives after signing out is dropped.
 */
class AccountController(private val api: ServerApi, private val vault: CredentialVault, private val work: Executor, private val sessions: SessionVault? = null) {
    /** Null where there is no watch to hand the session to. */
    var watch: HandoffController? = null

    var session by mutableStateOf<Session?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    /** True while the session kept from the last time is being tried. */
    var restoring by mutableStateOf(false)
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set
    var detail by mutableStateOf("")
        private set
    var updates by mutableStateOf<UpdateStatus?>(null)
        private set

    /** An order the server waits to hear a second time. */
    var order by mutableStateOf<Order?>(null)
        private set

    /** A backup received and not yet saved to a file. */
    var backup by mutableStateOf<String?>(null)
        private set

    @Volatile
    private var epoch = 0

    val rights: Set<Right> get() = session?.let { api.rights(it.role) }.orEmpty()

    fun remembered(target: Target): StoredCredentials? = vault.load(target.base)

    fun forget(target: Target) = vault.forget(target.base)

    fun hasSession(target: Target): Boolean = sessions?.load(target) != null

    /**
     * Takes up the session kept for one of [targets], after asking the server whether it is still good. A server that
     * cannot be reached leaves it in place: the first answer that refuses it ends it.
     */
    fun restore(targets: List<Target>) {
        val kept = sessions?.let { vault -> targets.mapNotNull(vault::load) }.orEmpty()
        if (kept.isEmpty() || session != null || restoring) return
        restoring = true
        clearNotice()
        val mine = epoch
        work.execute {
            var good: Session? = null
            var unreached: Session? = null
            var lost: Lost? = null
            var over = false
            for (candidate in kept) {
                when (val answer = runCatching { api.resume(candidate) }.getOrNull()) {
                    is Answered.Ok -> good = answer.value
                    Answered.Expired, Answered.Forbidden -> {
                        sessions?.forget(candidate.target.base)
                        over = true
                    }
                    is Answered.None -> if (answer.reason == Lost.UNREACHABLE || answer.reason == Lost.NO_NETWORK) {
                        unreached = unreached ?: candidate
                    } else {
                        lost = answer.reason
                    }
                    else -> Unit
                }
                if (good != null) break
            }
            synchronized(this) {
                if (mine != epoch) return@execute
                restoring = false
                session = good ?: unreached
                if (session == null) notice = if (over) Notice.EXPIRED else lost?.let(::noticeOf)
            }
        }
    }

    fun clearNotice() {
        notice = null
        detail = ""
    }

    /** One thing at a time; [done] runs only when nobody signed out in the meantime. */
    private fun <T> start(ask: () -> T, done: (T) -> Unit) {
        if (busy) return
        busy = true
        clearNotice()
        val mine = epoch
        work.execute {
            val result = runCatching(ask)
            synchronized(this) {
                if (mine != epoch) return@execute
                busy = false
                result.fold(done) { notice = Notice.UNEXPECTED }
            }
        }
    }

    fun signIn(target: Target, user: String, password: String, code: String, remember: Boolean) =
        start({ api.login(target, user, password, code) }) { result ->
            when (result) {
                is Login.Ok -> {
                    session = result.session
                    sessions?.save(result.session)
                    // Only what the server accepted is kept, and the one-time code never is.
                    if (remember) vault.save(target.base, user, password) else vault.forget(target.base)
                }
                Login.CodeRequired -> notice = Notice.CODE_REQUIRED
                Login.Refused -> notice = Notice.WRONG_LOGIN
                Login.TooMany -> notice = Notice.TOO_MANY
                Login.NoAccounts -> notice = Notice.NO_ACCOUNTS
                Login.Unexpected -> notice = Notice.UNEXPECTED
                is Login.None -> notice = noticeOf(result.reason)
            }
        }

    /** Forgets the session on the phone at once, and then tells the server. */
    fun signOut() {
        val old = session ?: return
        sessions?.forget(old.target.base)
        drop()
        work.execute { runCatching { api.logout(old) } }
    }

    /** The server no longer takes the session: it is not kept either, and the sign-in says why. */
    fun expire() {
        val old = session ?: return
        sessions?.forget(old.target.base)
        drop()
        notice = Notice.EXPIRED
    }

    /** Leaves the session without forgetting it: the server configured is another one now. */
    @Synchronized
    fun drop() {
        epoch++
        if (session != null) watch?.ended()
        session = null
        updates = null
        order = null
        backup = null
        busy = false
        restoring = false
        clearNotice()
    }

    private fun <T> asked(ask: (Session) -> Answered<T>, done: (T) -> Unit) {
        val current = session ?: return
        start({ ask(current) }) { result ->
            when (result) {
                is Answered.Ok -> done(result.value)
                Answered.Expired -> expire()
                Answered.Forbidden -> notice = Notice.FORBIDDEN
                is Answered.Refused -> {
                    detail = result.reason
                    notice = Notice.REFUSED
                }
                is Answered.None -> notice = noticeOf(result.reason)
            }
        }
    }

    /** Reads the state again, keeping the word about the action just made. */
    fun refreshUpdates(after: Notice? = null) {
        if (Right.SEE_UPDATES !in rights) return
        asked({ api.updates(it) }) {
            updates = it
            notice = after
        }
    }

    fun check(component: String) {
        if (Right.CHECK_UPDATES !in rights || updates?.github != true) return
        asked({ api.check(it, component) }) { refreshUpdates(if (it == Checked.UP_TO_DATE) Notice.UP_TO_DATE else Notice.PLAN_READY) }
    }

    /** Only the plan on the screen, and only when the server still offers to install it. */
    fun install() {
        val plan = updates?.plan ?: return
        if (Right.INSTALL_UPDATES !in rights || !plan.installable) return
        order = null
        asked({ api.install(it, plan) }) { heard(plan.component, plan, it) }
    }

    fun cancelScheduled() {
        if (Right.INSTALL_UPDATES !in rights || updates?.scheduled == null) return
        asked({ api.cancelScheduled(it) }) { refreshUpdates(Notice.DONE) }
    }

    fun rollback(component: String) {
        if (Right.INSTALL_UPDATES !in rights || updates?.programs?.any { it.id == component && it.canRestore } != true) return
        order = null
        asked({ api.rollback(it, component) }) { heard(component, null, it) }
    }

    private fun heard(component: String, plan: Plan?, confirmation: String?) {
        if (confirmation == null) refreshUpdates(Notice.STARTED) else order = Order(component, plan, confirmation)
    }

    /** The second step. It is sent once: after a refusal the order starts again from the first one. */
    fun confirmOrder() {
        val waiting = order ?: return
        if (busy || Right.INSTALL_UPDATES !in rights) return
        order = null
        asked({
            if (waiting.plan == null) api.rollback(it, waiting.component, waiting.confirmation)
            else api.install(it, waiting.plan, waiting.confirmation)
        }) { refreshUpdates(Notice.STARTED) }
    }

    fun dropOrder() {
        order = null
    }

    fun upload(upload: Upload) {
        if (Right.INSTALL_UPDATES !in rights || updates?.upload != true) return
        asked({ api.upload(it, upload) }) { refreshUpdates(Notice.PLAN_READY) }
    }

    fun makeBackup(passphrase: String) {
        if (Right.BACKUP !in rights || passphrase.length < PASSPHRASE_MIN) return
        asked({ api.backup(it, passphrase) }) { backup = it }
    }

    fun backupSaved() {
        backup = null
    }

    private fun noticeOf(reason: Lost): Notice = when (reason) {
        Lost.UNREACHABLE -> Notice.UNREACHABLE
        Lost.CERTIFICATE -> Notice.CERTIFICATE
        Lost.NO_NETWORK -> Notice.NO_NETWORK
        Lost.TOO_LARGE -> Notice.TOO_LARGE
        Lost.DOWNGRADE -> Notice.DOWNGRADE
    }
}
