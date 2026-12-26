// =============================================================================
// SYNWAVE - ConsoleController.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The pages about the unit itself: its configuration, how it is reached, the level ceiling, the channels of the alarms and
// what runs in it. Every change waits for a person and the server decides.
package es.electrohobby3d.synwave

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import java.util.concurrent.Executor

class ConsoleController(api: StationApi, work: Executor) : RemoteController(api, work) {
    var config by mutableStateOf<ServerConfig?>(null)
        private set
    /** Counts the settings saved, so that what was typed is dropped once the server took it. */
    var saved by mutableStateOf(0)
        private set
    var pairing by mutableStateOf<Pairing?>(null)
        private set
    var code by mutableStateOf<PairingCode?>(null)
        private set
    var links by mutableStateOf<MuxLinks?>(null)
        private set
    var mqttConnected by mutableStateOf<Boolean?>(null)
        private set
    var ceiling by mutableStateOf<Ceiling?>(null)
        private set
    var notices by mutableStateOf<Notices?>(null)
        private set
    var capabilities by mutableStateOf<Capabilities?>(null)
        private set
    var serverVersion by mutableStateOf<String?>(null)
        private set
    var systemPackages by mutableStateOf<SystemPackages?>(null)
        private set

    override fun forget() {
        config = null
        pairing = null
        code = null
        links = null
        mqttConnected = null
        ceiling = null
        notices = null
        capabilities = null
        serverVersion = null
        systemPackages = null
    }

    fun refreshConfig() = read("/api/admin/settings") { config = serverConfigOf(it.data) }

    fun saveConfig(body: String) {
        if (!administrator) return
        order(
            { at, _ -> api.put(at.target, at.bearer, "/api/admin/settings", body) },
            { answer -> serverConfigOf(answer.data)?.let { config = it }; saved++ },
            {},
        )
    }

    fun restart() {
        if (!administrator) return
        order({ at, _ -> api.restart(at.target, at.bearer) }, {})
    }

    fun refreshSystemPackages() {
        if (!administrator && me != null) return
        // The confirmation the server asked for stays until a new list or an upgrade takes its place.
        read(SYSTEM_PACKAGES_ROUTE, quiet = true) { answer ->
            val next = systemPackagesOf(answer.data)
            val asked = systemPackages?.takeIf { it.digest == next.digest }?.confirmation.orEmpty()
            systemPackages = next.copy(confirmation = asked)
        }
    }

    fun checkSystemPackages() {
        if (!administrator) return
        order(
            { at, _ -> api.station(at.target, at.bearer, "$SYSTEM_PACKAGES_ROUTE/check", "{}") },
            { answer -> systemPackages = systemPackagesOf(answer.data) },
            {},
        )
    }

    /** The first time the server only asks to confirm; the same order with its confirmation is the one that runs. */
    fun upgradeSystemPackages(digest: String) {
        val found = systemPackages ?: return
        if (!administrator || !found.canUpgrade || found.digest != digest) return
        order(
            { at, _ -> api.station(at.target, at.bearer, "$SYSTEM_PACKAGES_ROUTE/apply", systemUpgradeBody(digest, found.confirmation)) },
            { answer -> systemPackages = systemPackagesOf(answer.data) },
            {},
        )
    }

    fun refreshNetwork() {
        read("/api/mux-status") { links = muxLinksOf(it.data) }
        // Only an administrator is given these; for anybody else the parts are left out.
        read("/api/pairing/settings", quiet = true) { pairing = pairingOf(it.data) }
        read("/api/admin/system", quiet = true) {
            val mqtt = it.data.optJSONObject("mqtt")
            mqttConnected = if (mqtt?.optBoolean("configured") == true) mqtt.optBoolean("connected") else null
        }
    }

    fun switchPairing(name: String, on: Boolean) {
        if (!administrator) return
        order(
            { at, _ -> api.station(at.target, at.bearer, "/api/pairing/settings", pairingSwitchBody(name, on)) },
            { answer -> pairing = pairingOf(answer.data); if (name == "pairing") code = null },
            {},
        )
    }

    fun makePairingCode() {
        val target = access?.target ?: return
        if (!administrator || !target.base.startsWith("https://")) return
        order(
            { at, _ -> api.station(at.target, at.bearer, "/api/pairing/code", org.json.JSONObject().put("origin", at.target.base).toString()) },
            { answer -> code = pairingCodeOf(answer.data) },
            {},
        )
    }

    fun refreshCeiling() = read("/api/v1/transmitter/level-ceiling", quiet = true) { ceiling = ceilingOf(it.data) }

    /** [from] is the ceiling the person saw when confirming: a change meanwhile is not sent. */
    fun saveCeiling(from: Double?, to: Double) {
        if (!may(LEVEL_CEILING) || ceiling?.level != from) return
        order({ at, actor -> api.send(at.target, at.bearer, actor, ceilingCommand(from, to)) }, ::refreshCeiling)
    }

    fun refreshNotices() = read("/api/v1/notifications") { notices = noticesOf(it.data) }

    fun testNotice(channel: String) {
        if (!may(ADMINISTER)) return
        order({ at, actor -> api.send(at.target, at.bearer, actor, testNoticeCommand(channel)) }, ::refreshNotices)
    }

    fun refreshAbout() {
        val at = access ?: return
        val mine = epoch
        work.execute {
            val version = runCatching { api.version(at.target) }.getOrNull()
            synchronized(this) { if (mine == epoch) serverVersion = version }
        }
        read("/api/v1/capabilities", quiet = true) { capabilities = capabilitiesOf(it.data) }
        read("/api/mux-status", quiet = true) { links = muxLinksOf(it.data) }
    }
}
