// =============================================================================
// SYNWAVE - OutputsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Tests of the overview of all outputs: what is read and the one setting that a switch writes.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OutputsTest {
    @Test
    fun everyOutputIsReadWithWhatIsKnownOfIt() {
        val outputs = outputsOf(
            JSONObject(
                """{"fm":[{"channel":1,"enabled":true,"frequency_hz":87500000,"name":null}],
                "dab":[{"channel":4,"enabled":false,"block":"5A","label":"Four"}]}""",
            ),
        )
        assertEquals(listOf("fm.1.enabled", "dab.4.enabled"), outputs.map { it.setting })
        assertEquals(listOf(true, false), outputs.map { it.enabled })
        assertEquals("87500000", outputs[0].tune)
        assertNull(outputs[0].name)
        assertEquals("Four", outputs[1].name)
    }

    @Test
    fun aSwitchWritesOneSettingWithTheConfirmation() {
        val command = settingCommand(7, "dab.3.enabled", true)
        assertEquals("/api/v1/settings", command.route)
        assertEquals("settings.write", command.action)
        val parameters = command.parameters!!
        assertEquals(7, parameters.getLong("base_generation"))
        assertEquals(true, parameters.getJSONObject("changes").getBoolean("dab.3.enabled"))
        assertEquals(true, parameters.getBoolean("confirm"))
    }
}
