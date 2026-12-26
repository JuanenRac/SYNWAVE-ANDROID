// =============================================================================
// SYNWAVE - ConsoleTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The pages about the unit, the coding of a station, the level ceiling and the FM figures.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import es.electrohobby3d.synwave.network.Target
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

private const val CONFIG = """{"groups":[{"id":"session","items":[
{"key":"session.duration_s","type":"integer","value":43200,"default":43200,"min":300,"max":604800,"unit":"s","editable":true,"applies":"now","source":"default"},
{"key":"panel.pin","type":"boolean","value":true,"default":false,"editable":false,"applies":"restart","source":"environment"},
{"key":"analyzer.dab_mask","type":"choice","value":"other_cases","default":"other_cases","choices":["other_cases","critical_area"],"editable":true,"applies":"restart","source":"saved"}]}],
"restart_pending":true}"""

private const val ENCODERS = """{"encoder":"synwave","encoders":{"synwave":true,"odr":false},"encoder_capabilities":[
{"id":"synwave","name":"SYNWAVE-ENCODER","installed":true,"codecs":{"dab+":{"channel_modes":{"stereo":[64,96]}}},
"options":[{"field":"psy_model","values":["improved","classic","new"],"default":"","codecs":["dab+"]}]}]}"""

private class ConsoleFake(var role: String = "administrator") : StationApi(Http { _, _ -> null }) {
    val sent = mutableListOf<Pair<String, String>>()
    var ceiling = """{"level_dbm":10,"set_by":"a","set_at":"t","simulated":true}"""
    var packages = """{"enabled":true,"available":true,"pending":false,"quiet":true,"report":{"state":"done","action":"list",
"packages":[{"name":"openssl","from":"1","to":"2"}],"digest":"abc","reboot_required":false,"blocked":null,"error":null}}"""

    override fun station(target: Target, bearer: String, route: String, body: String): Answered<Envelope> {
        sent.add("POST $route" to body)
        val asked = route.endsWith("/apply") && !JSONObject(body).has("confirmation")
        return ok(if (asked) packages.dropLast(1) + ""","confirmation":{"id":"c1"}}""" else packages)
    }

    private fun ok(data: String) = Answered.Ok(Envelope(JSONObject(data), "boot"))

    override fun read(target: Target, bearer: String, route: String): Answered<Envelope> = when (route) {
        "/api/v1/me" -> ok("""{"actor":"a","role":"$role","permissions":["read","administer","level_ceiling"]}""")
        "/api/admin/settings" -> ok(CONFIG)
        "/api/admin/update/system" -> ok(packages)
        "/api/v1/transmitter/level-ceiling" -> ok(ceiling)
        else -> Answered.Refused("NOT_FOUND")
    }

    override fun put(target: Target, bearer: String, route: String, body: String): Answered<Envelope> {
        sent.add("PUT $route" to body)
        return ok(CONFIG)
    }

    override fun send(target: Target, bearer: String, actor: String, command: Command): Answered<Envelope> {
        sent.add(command.route to command.parameters.toString())
        return ok("{}")
    }
}

class ConsoleTest {
    private fun console(api: ConsoleFake, signedIn: Boolean = true): ConsoleController {
        val console = ConsoleController(api, { it.run() })
        console.use(Access(Target("https://192.168.1.2:443"), "t", signedIn))
        return console
    }

    @Test
    fun theSystemPackagesAreUpgradedOnlyAsListedAndConfirmedTwice() {
        val api = ConsoleFake()
        val console = console(api)
        console.refreshSystemPackages()
        val found = console.systemPackages!!
        assertTrue(found.canUpgrade)
        assertEquals(listOf(SystemPackage("openssl", "1", "2")), found.packages)
        console.upgradeSystemPackages("another")
        assertTrue(api.sent.isEmpty())
        console.upgradeSystemPackages("abc")
        assertEquals("c1", console.systemPackages!!.confirmation)
        console.upgradeSystemPackages("abc")
        assertEquals(listOf(false, true), api.sent.map { JSONObject(it.second).has("confirmation") })
    }

    @Test
    fun thePackagesAreNotUpgradedWithTheTransmitterNotQuietOrByAnotherRole() {
        for (change in listOf("\"quiet\":true" to "\"quiet\":false", "\"blocked\":null" to "\"blocked\":\"new_distribution\"", "\"pending\":false" to "\"pending\":true")) {
            val api = ConsoleFake()
            api.packages = api.packages.replace(change.first, change.second)
            val console = console(api)
            console.refreshSystemPackages()
            assertFalse(console.systemPackages!!.canUpgrade)
            console.upgradeSystemPackages("abc")
            assertTrue(api.sent.isEmpty())
        }
        val engineer = ConsoleFake(role = "engineer")
        val console = console(engineer)
        console.refreshSystemPackages()
        console.upgradeSystemPackages("abc")
        console.checkSystemPackages()
        assertTrue(engineer.sent.isEmpty())
    }

    @Test
    fun theConfigurationIsReadAndOnlyWhatMayChangeIsSent() {
        val config = serverConfigOf(JSONObject(CONFIG))!!
        assertTrue(config.restartPending)
        assertEquals(listOf("session.duration_s", "panel.pin", "analyzer.dab_mask"), config.items.map { it.key })
        assertNull(settingsChangeBody(config, emptyMap()))
        assertNull(settingsChangeBody(config, mapOf("session.duration_s" to "10")))
        assertNull(settingsChangeBody(config, mapOf("panel.pin" to "false")))
        assertNull(settingsChangeBody(config, mapOf("analyzer.dab_mask" to "other")))
        val changes = JSONObject(settingsChangeBody(config, mapOf("session.duration_s" to "3600", "analyzer.dab_mask" to null))!!).getJSONObject("changes")
        assertEquals(3600, changes.getLong("session.duration_s"))
        assertTrue(changes.isNull("analyzer.dab_mask"))
        assertTrue(emptyMap<String, String?>().typing(config.items[0], "43200").isEmpty())
        assertEquals("1 h 5 s", spanText(3605))
        assertEquals("dab mask", plainName("analyzer.dab_mask"))
    }

    @Test
    fun onlyAnAdministratorSavesTheConfiguration() {
        val engineer = ConsoleFake("engineer")
        console(engineer).apply { refreshConfig() }.saveConfig("""{"changes":{}}""")
        assertTrue(engineer.sent.isEmpty())
        val api = ConsoleFake()
        val console = console(api)
        console.refreshConfig()
        console.saveConfig("""{"changes":{"session.duration_s":3600}}""")
        assertEquals("PUT /api/admin/settings", api.sent.single().first)
        assertEquals(1, console.saved)
    }

    @Test
    fun theCeilingIsConfirmedOnlyWhenRaisedAndNotOverAChange() {
        val api = ConsoleFake()
        val console = console(api)
        console.refreshConfig()
        console.refreshCeiling()
        assertEquals(10.0, console.ceiling!!.level!!, 0.0)
        console.saveCeiling(5.0, 4.0)
        assertTrue(api.sent.isEmpty())
        console.saveCeiling(10.0, 4.0)
        assertFalse(JSONObject(api.sent.single().second).getBoolean("confirm"))
        assertTrue(ceilingCommand(4.0, 8.0).parameters!!.getBoolean("confirm"))
        assertTrue(ceilingCommand(null, -20.0).parameters!!.getBoolean("confirm"))
        assertNull(parseCeiling("41"))
        assertEquals(-3.5, parseCeiling("-3,46")!!, 0.0)
        assertTrue(JSONObject(limitBody(2, " ")!!).isNull("max_level_db"))
        assertNull(limitBody(2, "1"))
    }

    @Test
    fun aServerWithoutAPartLeavesItOutWithoutAWord() {
        val console = console(ConsoleFake())
        console.refreshAbout()
        assertNull(console.capabilities)
        assertNull(console.notice)
        console.refreshNotices()
        assertEquals(Notice.NOT_OFFERED, console.notice)
    }

    @Test
    fun onlyPublishedEncodersAndRatesAreOffered() {
        val encoders = encodersOf(JSONObject(ENCODERS))
        assertEquals(EncoderProblem.NOT_INSTALLED, encoders.problem("odr", "dab+", "stereo", 96))
        assertEquals(EncoderProblem.BIT_RATE, encoders.problem("", "dab+", "stereo", 128))
        assertEquals(EncoderProblem.BIT_RATE, encoders.problem("synwave", "dab", "stereo", 96))
        assertNull(encoders.problem("synwave", "dab+", "stereo", 96))
        assertEquals(listOf("improved", "classic"), encoders.psyFor("", "dab+"))
        assertTrue(encoders.psyFor("", "dab").isEmpty())
        assertTrue(encoders.takesPsy)
        assertNull(encodersOf(JSONObject("{}")).installed)
    }

    @Test
    fun everyDabLanguageHasACodeAndAName() {
        // ETSI TS 101 756: the European languages 0x01 to 0x2B and the international ones 0x45 to 0x7F.
        assertEquals((0x01..0x2B).toList() + (0x45..0x7F).toList(), DAB_LANGUAGES.keys.toList())
        assertEquals("Spanish", dabLanguageName(0x0A, Locale.ENGLISH))
        assertEquals("Español", dabLanguageName(0x0A, Locale.forLanguageTag("es")))
        assertEquals("Japanese", dabLanguageName(0x69, Locale.ENGLISH))
        assertEquals("0x40", dabLanguageName(0x40, Locale.ENGLISH))
        assertEquals(DAB_LANGUAGES.size, dabLanguagesByName(Locale.ENGLISH).map { it.first }.toSet().size)
    }

    @Test
    fun thePairingTextIsWhatTheOtherPhoneReads() {
        val cert = "a".repeat(64)
        val code = pairingCodeOf(
            JSONObject().put("code", "ABCD1234").put("origin", "https://192.168.1.20:443").put("cert_fingerprint", cert).put("expires_at", "t"),
        )!!
        val said = pairTextOf(code.text)!!
        assertEquals("https://192.168.1.20:443", said.origin)
        assertNull(pairingOf(JSONObject("{}")))
    }

    @Test
    fun theFiguresOfTheAnalyzerAndTheClockAreRead() {
        val fm = analyzerFmOf(JSONObject("""{"reading":{"simulated":true,"stale":false,"fm":{"status":"ok","peak_deviation_hz":76000,"pilot_deviation_hz":null}}}"""))!!
        assertEquals(2, DEVIATION_SCALE.zone(fm.peakDeviationHz!! / 1000))
        assertNull(fm.pilotDeviationHz)
        assertEquals(0f, MPX_SCALE.fill(null), 0f)
        assertNull(analyzerFmOf(JSONObject("""{"reading":null}""")))
        assertEquals("2:00:05", clockText(7205))
        val state = stationOf(JSONObject("""{"transmitter":{"reference":{"source":"GNSS","lost_at":"t","remaining_s":{"fm":60,"dab":null}}}}"""))
        assertEquals(60L, state.holdoverFm)
        assertNull(state.holdoverDab)
    }

    @Test
    fun theNewChangesAreOffAsShipped() {
        listOf(
            Feature.STATION_ENCODER, Feature.STATION_LANGUAGE, Feature.STATION_LEVELLER, Feature.SERVER_CONFIG_EDIT, Feature.PAIRING_SWITCHES, Feature.CEILING_EDIT,
            Feature.NOTICE_TEST, Feature.EWS_END,
            Feature.RDS_TRAFFIC, Feature.RDS_SOURCES, Feature.STATION_OUTPUT,
        ).forEach { assertTrue(it.name, it.changes && !it.shipped) }
    }

    @Test
    fun everySecretIsTypedInTheFieldWithTheEye() {
        File("src/main/java").walk().filter { it.extension == "kt" && it.name != "SecretField.kt" }.forEach {
            val text = it.readText()
            assertFalse(it.name, "PasswordVisualTransformation" in text || "KeyboardType.Password" in text)
        }
    }
}
