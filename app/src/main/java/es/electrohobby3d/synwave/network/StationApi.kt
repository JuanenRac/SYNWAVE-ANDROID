// =============================================================================
// SYNWAVE - StationApi.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Reads and orders of /api/v1 and of the server program. The orders that lead to a transmission are in Air.kt and are
// sent only on a person's confirmation.
package es.electrohobby3d.synwave.network

import es.electrohobby3d.synwave.*
import es.electrohobby3d.synwave.model.*
import org.json.JSONException
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/** The data of an answer and the start of the server that gave it. */
data class Envelope(val data: JSONObject, val bootId: String)

/** An order of the command schema: who, what and on what. [parameters] is left out when there are none. */
data class Command(val route: String, val action: String, val target: String, val parameters: JSONObject? = null) {
    fun body(actor: String, id: String, time: String): String {
        val body = JSONObject().put("command_id", id).put("actor", actor).put("target", target).put("action", action).put("timestamp_utc", time)
        parameters?.let { body.put("parameters", it) }
        return body.toString()
    }
}

private fun segment(value: String): String = URLEncoder.encode(value, "UTF-8")

fun acknowledgeCommand(alarmId: String) = Command("/api/v1/alarms/${segment(alarmId)}/acknowledge", "alarm.acknowledge", alarmId)

fun clearFaultCommand(alarmId: String) =
    Command("/api/v1/maintenance/clear-fault", "fault.clear", alarmId, JSONObject().put("alarm_id", alarmId))

fun muteCommand() = Command("/api/v1/rf/inhibit", "rf.inhibit", "rf")

fun timetableCommand(baseRevision: Long, timetable: JSONObject) = Command(
    "/api/v1/programme/timetable", "programme.timetable", "programme", JSONObject().put("base_revision", baseRevision).put("timetable", timetable),
)

fun overrideCommand(fields: Fields, minutes: Int?): Command {
    val parameters = JSONObject().put("changes", fields.toJson())
    if (minutes != null) parameters.put("minutes", minutes)
    return Command("/api/v1/programme/override", "programme.override", "programme", parameters)
}

/** One setting of the server, confirmed by the person; all or nothing, on the generation it was read at. */
fun settingCommand(baseGeneration: Long, key: String, value: Boolean) = Command(
    "/api/v1/settings", "settings.write", "settings",
    JSONObject().put("base_generation", baseGeneration).put("changes", JSONObject().put(key, value)).put("confirm", true),
)

fun releaseCommand() = Command("/api/v1/programme/release", "programme.release", "programme")

fun createCommand(txnId: String, baseGeneration: Long, settings: JSONObject) = Command(
    "/api/v1/config-transactions", "config.create", "config",
    JSONObject().put("txn_id", txnId).put("base_generation", baseGeneration).put("settings", settings),
)

fun stepCommand(txnId: String, step: String) = Command("/api/v1/config-transactions/${segment(txnId)}/$step", "config.$step", txnId)

fun newIdentifier(): String = UUID.randomUUID().toString().replace("-", "")

private const val LONG_ANSWER = 1024 * 1024

open class StationApi(private val http: Http) {
    open fun read(target: Target, bearer: String, route: String): Answered<Envelope> =
        answer(http.send(target, "GET", route, bearer, limit = LONG_ANSWER))

    open fun send(target: Target, bearer: String, actor: String, command: Command): Answered<Envelope> {
        val time = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString()
        return post(target, bearer, command.route, command.body(actor, newIdentifier(), time))
    }

    /** The one change sent with PUT: the settings of the server. */
    open fun put(target: Target, bearer: String, route: String, body: String): Answered<Envelope> =
        answer(http.send(target, "PUT", route, bearer, Payload.json(body), limit = LONG_ANSWER))

    /** The version of the server, the one route that answers without the envelope; null when it does not say. */
    open fun version(target: Target): String? {
        val got = http.send(target, "GET", "/api/info") as? Reply.Got ?: return null
        if (got.status != 200) return null
        return runCatching { JSONObject(got.body).optString("version") }.getOrNull()?.ifEmpty { null }
    }

    open fun restart(target: Target, bearer: String): Answered<Envelope> =
        post(target, bearer, "/api/admin/system/restart", JSONObject().put("confirm", true).toString())

    /** Where the receiver of the analyzer listens. Reception only. */
    open fun tune(target: Target, bearer: String, body: String): Answered<Envelope> = post(target, bearer, "/api/analyzer/tuning", body)

    /** An order on a route of the streaming stations, sent once. */
    open fun station(target: Target, bearer: String, route: String, body: String): Answered<Envelope> = post(target, bearer, route, body)

    private fun post(target: Target, bearer: String, route: String, body: String) =
        answer(http.send(target, "POST", route, bearer, Payload.json(body), limit = LONG_ANSWER))
}

/** An order answers with the command and the resource; a read with the data itself. */
fun answer(reply: Reply): Answered<Envelope> = when (reply) {
    is Reply.None -> Answered.None(reply.reason)
    is Reply.Got -> when {
        reply.status == 401 -> Answered.Expired
        reply.status == 403 -> Answered.Forbidden
        reply.status == 404 -> Answered.Refused("NOT_FOUND")
        reply.status !in 200..299 -> Answered.Refused(refusalOf(reply.body))
        else -> try {
            val json = JSONObject(reply.body)
            val data = json.optJSONObject("data")
            if (json.optString("status") == "ok" && data != null) Answered.Ok(Envelope(data, json.optString("system_boot_id")))
            else Answered.Refused("")
        } catch (_: JSONException) {
            Answered.Refused("")
        }
    }
}
