// =============================================================================
// SYNWAVE - AccountModel.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Accounts, roles, updates and backup as the application sees them.
package es.electrohobby3d.synwave.model

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.*
import es.electrohobby3d.synwave.network.*

/** What an account may be offered. The server decides again on every request. */
enum class Right { SEE_UPDATES, CHECK_UPDATES, INSTALL_UPDATES, BACKUP }

/** A signed in account. [recoveryLeft] is set when it signed in with a recovery code. Kept in memory only and tied to the server it was given by. */
data class Session(val target: Target, val token: String, val name: String, val role: String, val twoFactor: Boolean, val recoveryLeft: Int? = null)

sealed interface Login {
    data class Ok(val session: Session) : Login

    /** The password was right and the account asks for a one-time code. */
    data object CodeRequired : Login

    data object Refused : Login

    data object TooMany : Login

    /** The server keeps no accounts. */
    data object NoAccounts : Login

    data object Unexpected : Login

    data class None(val reason: Lost) : Login
}

/** The answer to a request of a signed in account. */
sealed interface Answered<out T> {
    data class Ok<T>(val value: T) : Answered<T>

    /** The session is over. */
    data object Expired : Answered<Nothing>

    data object Forbidden : Answered<Nothing>

    /** The server said no, with its own short reason. */
    data class Refused(val reason: String) : Answered<Nothing>

    data class None(val reason: Lost) : Answered<Nothing>
}

data class Program(val id: String, val installed: String?, val canRestore: Boolean)

/** A package the server has checked and would install. */
data class Plan(val id: String, val component: String, val version: String, val current: String?, val installable: Boolean)

/** What the server says about updates. Anything it does not say is off. */
data class UpdateStatus(
    val enabled: Boolean,
    val github: Boolean = false,
    val upload: Boolean = false,
    val busy: Boolean = false,
    val programs: List<Program> = emptyList(),
    val plan: Plan? = null,
    val report: String? = null,
    val scheduled: Scheduled? = null,
)

enum class Checked { PLAN_READY, UP_TO_DATE }

/** An installation ([plan]) or a return ([plan] null) that the server has heard once and waits to hear again. */
data class Order(val component: String, val plan: Plan?, val confirmation: String)

/** A package and its signature as chosen on the phone. */
class Upload(val component: String, val fileName: String, val signature: String, val length: Long, val stream: () -> java.io.InputStream)

const val PACKAGE_MAX_BYTES = 100L * 1024 * 1024
const val SIGNATURE_MAX_BYTES = 4_096
const val PASSPHRASE_MIN = 12
const val BACKUP_MAX_BYTES = 8 * 1024 * 1024

/** The program a package is for, from its name; null when it is not a package of this system. */
fun componentOfPackage(fileName: String, system: String): String? =
    Regex("^$system-(server|studio)-\\d+\\.\\d+\\.\\d+\\.tgz$").matchEntire(fileName)?.groupValues?.get(1)

interface ServerApi {
    fun rights(role: String): Set<Right>

    fun login(target: Target, user: String, password: String, code: String): Login

    fun logout(session: Session)

    /** Asks whether a kept session is still good, and reads again who it belongs to. */
    fun resume(session: Session): Answered<Session> = Answered.Ok(session)

    fun updates(session: Session): Answered<UpdateStatus>

    /** Cancels an installation the server was to run later. */
    fun cancelScheduled(session: Session): Answered<Unit> = Answered.Refused("NOT_FOUND")

    fun check(session: Session, component: String): Answered<Checked>

    /**
     * The two steps of an installation. Without [confirmation] nothing changes and the answer is the identifier to
     * repeat the order with; null means the order was taken.
     */
    fun install(session: Session, plan: Plan, confirmation: String? = null): Answered<String?>

    /** Going back, in the same two steps as [install]. */
    fun rollback(session: Session, component: String, confirmation: String? = null): Answered<String?>

    fun upload(session: Session, upload: Upload): Answered<Unit>

    /** The encrypted file, as text. */
    fun backup(session: Session, passphrase: String): Answered<String>
}
