// =============================================================================
// SYNWAVE - MuxTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Tests of the supervision of the multiplex, the orders of the multiplexer and what the profile of the unit shows.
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

private const val SUPERVISION = """{"origin":"SIMULATED","measured_at":"2030-01-01T00:00:00Z",
"stations":{"enabled":true,"link":"ok","output":true,"channel":"5A","chain_state":"ok","total":2,"with_sound":1,"list":[
{"id":1,"name":"One","enabled":true,"on_air":"main","bitrate_kbps":96,"sound":true,"rms_dbfs":[-20.5,null],"alarms":[]},
{"id":2,"name":"Two","enabled":true,"on_air":"silence","bitrate_kbps":null,"sound":false,"rms_dbfs":null,"alarms":["SILENCE"]}]},
"chains":[{"channel":1,"link":"ok","state":"running","ensemble":"Demo","frames":10,"alarms":[],"reconfiguring":false,"reconfigurations":2,
"total":1,"with_sound":1,"list":[{"id":3,"bitrate_kbps":64,"sound":true,"rms_dbfs":[-12,-13]}],
"edi_destinations":[{"id":"a","kind":"udp","packets":5,"connected":null}]}],
"outputs":[{"kind":"eti","name":"x.eti","bytes":null,"bytes_per_s":null,"age_ms":null}],
"services":[{"unit":"synwave-server.service","state":"running","memory_bytes":1000,"cpu_percent":1.5},{"unit":"b.service","state":"unknown","memory_bytes":null,"cpu_percent":null}],
"host":{"cpus":4,"load_1m":0.5,"memory_free_bytes":10,"memory_total_bytes":40}}"""

private const val CONTROL = """{"enabled":true,"channel":1,"link":"ok","ensemble":{"label":"Demo","mode":1},"subchannels":[{"id":3,"bitrate_kbps":64}],
"services":[{"sid":49505,"label":"One"}],"reconfiguring":false,"reconfigurations":0,"multiplex_updates":1,"multiplex_refused":null,
"channels":[{"channel":1,"configured":true},{"channel":2,"configured":false}]}"""

private class MuxFake(var permissions: String = """["read","configure"]""") : StationApi(Http { _, _ -> null }) {
    val orders = mutableListOf<Pair<String, String>>()
    val reads = mutableListOf<String>()

    override fun read(target: Target, bearer: String, route: String): Answered<Envelope> {
        reads.add(route)
        val data = when (route.substringBefore('?')) {
            "/api/v1/me" -> """{"actor":"e","role":"engineer","permissions":$permissions}"""
            "/api/mux-status" -> SUPERVISION
            "/api/multiplex/control" -> CONTROL
            "/api/v1/equipment" -> """{"profile_version":"1.0","source":"factory","revision":2,"purpose":"DAB","dac_module":"ECO",
                "power_model":{"id":"m","pa_module_type":null,"pa_modules":2,"max_fm_w":null,"max_dab_w":50,"max_level_dbm":10},
                "features":{"fm":false,"rds":false,"dab":true,"dab_multiplex":true,"dab_streaming":true,"eti_edi":true}}"""
            else -> "{}"
        }
        return Answered.Ok(Envelope(JSONObject(data), "boot"))
    }

    override fun station(target: Target, bearer: String, route: String, body: String): Answered<Envelope> {
        orders.add(route to body)
        return Answered.Ok(Envelope(JSONObject("{}"), "boot"))
    }
}

class MuxTest {
    private val access = Access(Target("https://192.168.1.2:443"), "t", true)

    private fun controller(api: MuxFake, on: Boolean): MuxController = MuxController(api) { it.run() }.also {
        it.allows = { feature -> on && feature == Feature.MUX_CONTROL }
        it.use(access)
        it.refreshSupervision()
        it.refreshControl()
    }

    @Test
    fun theSupervisionIsReadAsTheServerSaysIt() {
        val view = muxSupervisionOf(JSONObject(SUPERVISION))!!
        assertTrue(view.simulated)
        assertEquals(2, view.stationsTotal)
        assertEquals(-20.5, view.stations[0].sound.left!!, 0.0001)
        assertNull(view.stations[0].sound.right)
        assertNull(view.stations[1].sound.left)
        assertEquals(listOf("SILENCE"), view.stations[1].alarms)
        assertEquals("Demo", view.chains[0].ensemble)
        assertNull(view.chains[0].destinations[0].connected)
        assertNull(view.files[0].bytes)
        assertEquals("unknown", view.services[1].state)
        assertNull(muxSupervisionOf(JSONObject("{}")))
    }

    @Test
    fun aMeterIsFilledFromMinusSixtyToZero() {
        assertEquals(0.5f, rmsFill(-30.0)!!, 0.001f)
        assertEquals(1f, rmsFill(3.0)!!, 0.001f)
        assertEquals(0f, rmsFill(-90.0)!!, 0.001f)
        assertNull(rmsFill(null))
        assertEquals(Tone.BAD, rmsTone(-3.0))
        assertEquals(Tone.WARN, rmsTone(-12.0))
        assertEquals(Tone.GOOD, rmsTone(-30.0))
        assertEquals(Tone.IDLE, rmsTone(null))
    }

    @Test
    fun theOrdersCarryTheirConfirmationAndRefuseWhatTheMultiplexerCannotTake() {
        val label = JSONObject(muxLabelBody(2, "C1", "Name", "Nm")!!)
        assertEquals("label", label.getString("order"))
        assertEquals(2, label.getInt("channel"))
        assertTrue(label.getBoolean("confirm"))
        assertEquals("Nm", label.getString("short_label"))
        assertFalse(JSONObject(muxLabelBody(1, null, "Name", "")!!).has("sid"))
        assertNull(muxLabelBody(1, null, "a\"b", ""))
        assertNull(muxLabelBody(1, null, "seventeen letters", ""))
        assertNull(muxLabelBody(1, "xyz", "Name", ""))
        assertTrue(JSONObject(muxProgrammeTypeBody(1, "C1", null)!!).isNull("code"))
        assertNull(muxProgrammeTypeBody(1, "C1", 32))
        assertEquals(3, JSONObject(muxAnnouncementBody(1, 1, listOf("alarm", "news"), 3, true)!!).getInt("subchannel"))
        assertFalse(JSONObject(muxAnnouncementBody(1, 1, emptyList(), null, false)!!).has("types"))
        assertNull(muxAnnouncementBody(1, 0, listOf("alarm"), 1, true))
        assertNull(muxAnnouncementBody(1, 1, emptyList(), 1, true))
        assertNull(muxInputBody(1, 64, true))
        assertNull(muxDestinationBody(1, 17, true))
        assertEquals("reconfigure", JSONObject(muxWholeBody(1, true)).getString("order"))
    }

    @Test
    fun theControlIsReadAndAnOrderGoesOnlyWithTheSwitchOfThePhone() {
        val off = MuxFake()
        controller(off, false).send(muxWholeBody(1, false))
        assertTrue(off.orders.isEmpty())
        val on = MuxFake()
        val mux = controller(on, true)
        assertEquals(listOf(1), mux.control!!.configured)
        assertEquals("C161", mux.control!!.services[0].sidHex)
        mux.send(muxWholeBody(1, false))
        assertEquals("/api/multiplex/control", on.orders.single().first)
    }

    @Test
    fun whoOnlyReadsSendsNoOrder() {
        val api = MuxFake("""["read"]""")
        val mux = controller(api, true)
        assertFalse(mux.mayLook())
        mux.send(muxWholeBody(1, false))
        assertTrue(api.orders.isEmpty())
    }

    @Test
    fun theRds2ProfileShowsAllThatCompleteShows() {
        assertTrue(RdsProfile.RDS2.shows(RdsProfile.COMPLETE))
        assertFalse(RdsProfile.COMPLETE.shows(RdsProfile.RDS2))
        assertEquals(RdsProfile.RDS2, rdsProfileOf(JSONObject("""{"preferences":{"rds_profile":"rds2"}}""")))
    }

    @Test
    fun aChoiceTheServerDoesNotTakeStandsForTheVisit() {
        val api = object : StationApi(Http { _, _ -> null }) {
            override fun read(target: Target, bearer: String, route: String): Answered<Envelope> = Answered.Ok(
                Envelope(
                    JSONObject(
                        when (route) {
                            "/api/v1/me" -> """{"actor":"e","role":"engineer","permissions":["read"]}"""
                            "/api/v1/preferences" -> """{"preferences":{"rds_profile":"basic"}}"""
                            else -> "{}"
                        },
                    ),
                    "boot",
                ),
            )

            override fun send(target: Target, bearer: String, actor: String, command: Command): Answered<Envelope> = Answered.Forbidden
        }
        val editors = EditorsController(api) { it.run() }
        editors.use(access)
        editors.refreshRds()
        editors.choose(RdsProfile.RDS2)
        editors.refreshRds()
        assertEquals(RdsProfile.RDS2, editors.profile)
        assertNull(editors.notice)
    }

    @Test
    fun theSupervisionOfTheInputsHasFiguresOnlyFromAReportThatIsRead() {
        val good = inputSupervisionOf(JSONObject("""{"enabled":true,"link":"ok","state":{"on_air":"Backup","alarms":1},
            "inputs":[{"input":"primary","health":"Faulty","open":false,"connected":null,"lost":3,"silent_ms":1500}]}"""))!!
        assertEquals("Backup", good.onAir)
        assertEquals(listOf("lost" to 3L), good.inputs[0].counters)
        assertFalse(good.inputs[0].open)
        assertNull(good.inputs[0].connected)
        val stale = inputSupervisionOf(JSONObject("""{"enabled":true,"link":"stale","state":{"on_air":"Backup"},"inputs":[{}]}"""))!!
        assertNull(stale.onAir)
        assertTrue(stale.inputs.isEmpty())
        assertNull(inputSupervisionOf(null))
    }

    @Test
    fun theProfileHidesWhatTheUnitIsNotFor() {
        val equipment = EquipmentController(MuxFake(), { it.run() })
        equipment.use(access)
        equipment.refreshProfile()
        val unit = equipment.profile!!
        assertEquals("DAB", unit.purpose)
        assertEquals(2, unit.power.paModules)
        assertFalse(pageShown(unit, Page.RDS))
        assertTrue(pageShown(unit, Page.STATIONS))
        assertTrue(pageShown(unit, Page.BROADCAST))
        assertFalse(shows(unit, "fm"))
        assertTrue(shows(unit, null))
        // Without a profile, or with one that cannot be read, everything is shown.
        assertTrue(Page.entries.all { pageShown(null, it) })
        assertTrue(Page.entries.all { pageShown(unit.copy(source = "unreadable"), it) })
        assertNull(unitProfileOf(JSONObject("{}")))
    }
}
