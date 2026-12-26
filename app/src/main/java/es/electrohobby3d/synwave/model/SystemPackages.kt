// =============================================================================
// SYNWAVE - model/SystemPackages.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The Debian packages of the machine (GET /api/admin/update/system), for an administrator. The server lists what would
// be upgraded and upgrades exactly that list; it never restarts the machine by itself.
package es.electrohobby3d.synwave.model

import org.json.JSONObject

const val SYSTEM_PACKAGES_ROUTE = "/api/admin/update/system"

data class SystemPackage(val name: String, val from: String, val to: String)

data class SystemPackages(
    /** Switched on in the server. */
    val enabled: Boolean,
    /** The machine has the program that does it. */
    val available: Boolean,
    /** An order is waiting or being done. */
    val pending: Boolean,
    /** The transmitter is muted and disarmed. */
    val quiet: Boolean,
    /** "running", "done", "failed", or empty before the first check. */
    val state: String,
    /** "list" or "upgrade". */
    val action: String,
    val packages: List<SystemPackage>,
    val digest: String,
    val rebootRequired: Boolean,
    val blocked: String,
    val error: String,
    /** What the server asks to have repeated before it upgrades. */
    val confirmation: String,
) {
    /** Only a finished list with something in it, that is not blocked, may be upgraded. */
    val canUpgrade: Boolean
        get() = enabled && available && !pending && quiet && state == "done" && action == "list" && packages.isNotEmpty() && blocked.isEmpty() && digest.isNotEmpty()
}

private fun JSONObject.said(name: String): String = if (isNull(name)) "" else optString(name)

fun systemPackagesOf(data: JSONObject): SystemPackages {
    val report = data.optJSONObject("report") ?: JSONObject()
    val list = report.optJSONArray("packages")
    val packages = (0 until (list?.length() ?: 0)).mapNotNull { index ->
        list?.optJSONObject(index)?.let { SystemPackage(it.said("name"), it.said("from"), it.said("to")) }
    }
    return SystemPackages(
        data.optBoolean("enabled"), data.optBoolean("available"), data.optBoolean("pending"), data.optBoolean("quiet"),
        report.said("state"), report.said("action"), packages, report.said("digest"), report.optBoolean("reboot_required"),
        report.said("blocked"), report.said("error"), data.optJSONObject("confirmation")?.said("id") ?: "",
    )
}

/** [confirmation] is empty the first time: the server answers with one, and the same order with it is the one that runs. */
fun systemUpgradeBody(digest: String, confirmation: String): String {
    val body = JSONObject().put("digest", digest).put("confirm", true)
    if (confirmation.isNotEmpty()) body.put("confirmation", confirmation)
    return body.toString()
}
