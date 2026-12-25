// =============================================================================
// SYNWAVE - EditorsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorsTest {
    @Test
    fun theProfilesShowMoreAndMore() {
        assertTrue(RdsProfile.COMPLETE.shows(RdsProfile.ADVANCED))
        assertFalse(RdsProfile.BASIC.shows(RdsProfile.INTERMEDIATE))
        assertEquals(RdsProfile.ADVANCED, rdsProfileOf(JSONObject("""{"preferences":{"rds_profile":"advanced"}}""")))
        assertNull(rdsProfileOf(JSONObject("{}")))
    }

    @Test
    fun rdsIsCheckedAndSentWhole() {
        val doc = rdsDocOf(JSONObject("""{"revision":4,"settings":{"enabled":false,"pi":"","ps":"RADIO","radiotext":"","pty":0,"new":1},"effective":{"ps":"RADIO"}}"""))!!
        assertNull(rdsProblem(doc.settings))
        assertEquals("pi", rdsProblem(JSONObject(doc.settings.toString()).put("enabled", true)))
        assertEquals("ps", rdsProblem(JSONObject(doc.settings.toString()).put("ps", "TOO LONG NAME")))
        val command = rdsCommand(doc.revision, doc.settings)
        assertEquals(4, command.parameters!!.getLong("base_revision"))
        assertEquals(1, command.parameters!!.getJSONObject("settings").getInt("new"))
        assertEquals(listOf(98.1, 104.5), frequenciesOf("98.1, 104.5"))
        assertNull(frequenciesOf("80.0"))
    }

    @Test
    fun theTimetableKeepsWhatIsNotEdited() {
        val doc = powerDocOf(JSONObject("""{"revision":2,"level_db":-3.0,"max_level_db":-1.0,"reason":"week","timetable":{"enabled":true,"week":[{"enabled":true,"level_db":-6,"from":"22:00","to":"06:00","priority":1,"days":[1,2]}],"dates":[],"default_level_db":null,"override_level_db":null,"override_until":"","ramp_seconds":30}}"""))!!
        assertTrue(slotFits(doc.plan.week[0], false, doc.limitDb))
        assertFalse(slotFits(doc.plan.week[0].copy(levelDb = 0.0), false, doc.limitDb))
        assertFalse(slotFits(doc.plan.week[0].copy(days = emptyList()), false, null))
        val body = JSONObject(powerBody(doc, doc.plan.copy(enabled = false)))
        assertEquals(2, body.getLong("base_revision"))
        assertFalse(body.getJSONObject("timetable").getBoolean("enabled"))
        assertEquals("", body.getJSONObject("timetable").getString("override_until"))
        assertTrue(body.getJSONObject("timetable").isNull("default_level_db"))
    }

    @Test
    fun theReceptionAndTheLevelStreamAreRead() {
        val rx = receptionOf(JSONObject("""{"enabled":true,"link":"ok","reading":{"status":"receiving","control":true,"switches":{"multicast":true,"format":"pcm"},"services":[{"sid":"E101","label":"One","codec":"MP2","bitrate_kbps":128,"selected":true},{}]}}"""))
        assertTrue(rx.multicast && rx.pcm && !rx.announce)
        assertEquals("MP2 128 kbit/s", rx.services.single().what)
        assertEquals("""E101""", JSONObject(receptionSwitch("send", true, "E101")).getString("sid"))
        val events = mutableListOf<Pair<String, String>>()
        readEvents("retry: 2000\nevent: levels\ndata: {\"meters\":[{\"id\":\"station:1\",\"peak_dbfs\":[-6,null],\"rms_dbfs\":[-12,-13]}]}\n\n".byteInputStream(), { true }) { name, data ->
            events.add(name to data)
        }
        val meter = levelFrameOf(events.single().second)!!.getValue("station:1")
        assertEquals(listOf(-6.0, null), meter.peak)
        assertNull(levelFrameOf("nothing"))
    }

    @Test
    fun theServerIsFoundAndPairedOnlyWithWhatAgrees() {
        val cert = "a".repeat(64)
        val said = pairTextOf("""synwave-pair:{"cert":"$cert","code":"ABCD1234","origin":"https://192.168.1.20:443","v":1}""")!!
        assertTrue(pairAgrees(said, JSONObject().put("origin", said.origin).put("cert_fingerprint", cert)))
        assertFalse(pairAgrees(said, JSONObject().put("origin", "https://other").put("cert_fingerprint", cert)))
        assertNull(pairTextOf("""synwave-pair:{"cert":"","code":"ABCD","origin":"http://192.168.1.20","v":1}"""))
        assertNull(pairTextOf("hello"))
        val answer = """{"service":"synwave","v":1,"reply":"0011","name":"box","port":443,"cert":""}"""
        assertEquals("https://192.168.1.20:443", foundOf(answer, "0011", "192.168.1.20")!!.address)
        assertNull(foundOf(answer, "ffff", "192.168.1.20"))
    }
}
