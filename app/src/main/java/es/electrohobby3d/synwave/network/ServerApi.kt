// =============================================================================
// SYNWAVE - ServerApi.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The accounts, updates and backup of SYNWAVE-SERVER.
package es.electrohobby3d.synwave.network

import es.electrohobby3d.synwave.*
import es.electrohobby3d.synwave.model.*
import org.json.JSONException
import org.json.JSONObject

const val SYSTEM_PREFIX = "synwave"

fun roleText(role: String): Int = when (role) {
    "viewer" -> R.string.role_viewer
    "operator" -> R.string.role_operator
    "engineer" -> R.string.role_engineer
    "service" -> R.string.role_service
    "administrator" -> R.string.role_administrator
    "auditor" -> R.string.role_auditor
    else -> R.string.role_unknown
}

private const val UPDATE = "/api/admin/update"
private const val DOWNLOAD_MS = 180_000

private fun json(text: String): JSONObject? = try {
    JSONObject(text)
} catch (_: JSONException) {
    null
}

private fun JSONObject.text(name: String): String? = if (isNull(name)) null else optString(name).ifEmpty { null }

/** The short reason of a refusal, or its code. */
private fun reasonOf(body: String): String {
    val error = json(body)?.optJSONObject("error") ?: return ""
    return error.optJSONObject("details")?.text("reason") ?: error.optString("code")
}

internal fun statusOf(data: JSONObject): UpdateStatus {
    val github = data.optBoolean("github")
    val upload = data.optBoolean("upload")
    val keyed = data.optBoolean("key_configured")
    val list = data.optJSONArray("components")
    val programs = (0 until (list?.length() ?: 0)).mapNotNull { list?.optJSONObject(it) }
        .map { Program(it.optString("id"), it.text("installed"), it.optBoolean("can_restore")) }
    val plan = data.optJSONObject("plan")?.let {
        val change = it.optString("change")
        // A step back is left to the console on the machine: the phone does not offer it.
        Plan(it.optString("plan_id"), it.optString("component"), it.optString("version"), it.text("installed"), change == "install" || change == "upgrade")
    }
    val report = data.optJSONObject("report")?.let { last ->
        listOf("action", "component", "version", "state").mapNotNull { last.text(it) }.joinToString(" ")
    }
    return UpdateStatus(github || upload, github && keyed, upload && keyed, data.optBoolean("busy"), programs, plan, report, scheduledOf(data))
}

class SynwaveApi(private val http: Http) : ServerApi {
    override fun rights(role: String): Set<Right> = when (role) {
        "administrator" -> Right.entries.toSet()
        // The technician looks after the programs, not after the accounts and their copy.
        "service" -> setOf(Right.SEE_UPDATES, Right.CHECK_UPDATES, Right.INSTALL_UPDATES)
        else -> emptySet()
    }

    override fun login(target: Target, user: String, password: String, code: String): Login {
        val body = JSONObject().put("user", user).put("password", password)
        if (code.isNotEmpty()) body.put("code", code)
        val reply = http.send(target, "POST", "/api/auth/login", payload = Payload.json(body.toString()))
        if (reply is Reply.None) return Login.None(reply.reason)
        val got = reply as Reply.Got
        if (got.status == 429) return Login.TooMany
        if (got.status == 401) return if (reasonOf(got.body) == "code_required") Login.CodeRequired else Login.Refused
        val data = json(got.body)?.optJSONObject("data")
        if (got.status != 200 || data == null) return Login.Unexpected
        val token = data.text("token") ?: return Login.Unexpected
        val left = if (data.has("recovery_codes_left")) data.optInt("recovery_codes_left") else null
        val session = Session(target, token, data.optString("actor"), data.optString("role"), false, left)
        val account = call(session, "GET", "/api/auth/account") { it.optBoolean("two_factor") }
        return Login.Ok(session.copy(twoFactor = (account as? Answered.Ok)?.value == true))
    }

    override fun resume(session: Session): Answered<Session> =
        call(session, "GET", "/api/auth/account") {
            session.copy(name = it.optString("actor"), role = it.optString("role"), twoFactor = it.optBoolean("two_factor"))
        }

    override fun logout(session: Session) {
        http.send(session.target, "POST", "/api/auth/logout", session.token, Payload.json("{}"))
    }

    override fun updates(session: Session): Answered<UpdateStatus> = call(session, "GET", UPDATE, read = ::statusOf)

    override fun cancelScheduled(session: Session): Answered<Unit> =
        call(session, "POST", "$UPDATE/cancel", Payload.json("{}")) {}

    override fun check(session: Session, component: String): Answered<Checked> =
        call(session, "POST", "$UPDATE/github", Payload.json(JSONObject().put("component", component).toString()), readMs = DOWNLOAD_MS) {
            if (it.optJSONObject("plan")?.optString("change") == "same") Checked.UP_TO_DATE else Checked.PLAN_READY
        }

    override fun install(session: Session, plan: Plan, confirmation: String?): Answered<String?> =
        order(session, "install", JSONObject().put("plan_id", plan.id), confirmation)

    override fun rollback(session: Session, component: String, confirmation: String?): Answered<String?> =
        order(session, "rollback", JSONObject().put("component", component), confirmation)

    private fun order(session: Session, action: String, body: JSONObject, confirmation: String?): Answered<String?> {
        body.put("confirm", true)
        if (confirmation != null) body.put("confirmation", confirmation)
        return call(session, "POST", "$UPDATE/$action", Payload.json(body.toString())) { it.optJSONObject("confirmation")?.text("id") }
    }

    override fun upload(session: Session, upload: Upload): Answered<Unit> = call(
        session, "POST", "$UPDATE/upload", Payload("application/octet-stream", upload.length, upload.stream),
        mapOf("X-Synwave-File" to upload.fileName, "X-Synwave-Signature" to upload.signature), DOWNLOAD_MS,
    ) {}

    override fun backup(session: Session, passphrase: String): Answered<String> =
        call(session, "POST", "/api/admin/backup", Payload.json(JSONObject().put("passphrase", passphrase).toString()), limit = BACKUP_MAX_BYTES) { it.toString() }

    private fun <T> call(
        session: Session,
        method: String,
        route: String,
        payload: Payload? = null,
        headers: Map<String, String> = emptyMap(),
        readMs: Int = 30_000,
        limit: Int = 65_536,
        read: (JSONObject) -> T,
    ): Answered<T> = when (val reply = http.send(session.target, method, route, session.token, payload, headers, limit, readMs)) {
        is Reply.None -> Answered.None(reply.reason)
        is Reply.Got -> when {
            reply.status == 401 -> Answered.Expired
            reply.status == 403 -> Answered.Forbidden
            reply.status !in 200..299 -> Answered.Refused(reasonOf(reply.body))
            else -> json(reply.body)?.optJSONObject("data")?.let { Answered.Ok(read(it)) } ?: Answered.Refused("")
        }
    }
}
