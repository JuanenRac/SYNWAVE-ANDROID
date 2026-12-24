// =============================================================================
// SYNWAVE - AccountApiTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Tests of what the server says about accounts and updates.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountApiTest {
    private val api = SynwaveApi(Http { _, _ -> null })
    private val session = Session(Target("https://192.0.2.10:443"), "t", "maria", "administrator", false)

    @Test
    fun whoUpdatesAndWhoBacksUp() {
        assertEquals(Right.entries.toSet(), api.rights("administrator"))
        assertEquals(setOf(Right.SEE_UPDATES, Right.CHECK_UPDATES, Right.INSTALL_UPDATES), api.rights("service"))
        listOf("viewer", "operator", "engineer", AUDITOR, "").forEach { assertTrue(it, api.rights(it).isEmpty()) }
    }

    @Test
    fun withoutANetworkNothingIsDone() {
        assertEquals(Login.None(Lost.NO_NETWORK), api.login(session.target, "maria", "a long password", ""))
        assertEquals(Answered.None(Lost.NO_NETWORK), api.updates(session))
        assertEquals(Answered.None(Lost.NO_NETWORK), api.backup(session, "a long passphrase"))
    }

    @Test
    fun whatTheServerDoesNotSayIsOff() {
        val status = statusOf(JSONObject("{}"))
        assertFalse(status.enabled || status.github || status.upload || status.busy)
        assertFalse(statusOf(JSONObject("""{"github":true}""")).github)
    }

    @Test
    fun theStateOfUpdatesAsTheServerSaysIt() {
        val status = statusOf(
            JSONObject(
                """{"github":true,"upload":false,"key_configured":true,"busy":false,
                "components":[{"id":"server","installed":"0.0.2","can_restore":true},{"id":"studio","installed":null,"can_restore":false}],
                "plan":{"plan_id":"p1","component":"server","version":"0.0.3","installed":"0.0.2","change":"upgrade"},
                "report":{"state":"done","action":"install","component":"server","version":"0.0.2"}}""",
            ),
        )
        assertTrue(status.enabled && status.github && !status.upload)
        assertEquals(listOf(Program("server", "0.0.2", true), Program("studio", null, false)), status.programs)
        assertEquals(Plan("p1", "server", "0.0.3", "0.0.2", true), status.plan)
        assertEquals("install server 0.0.2 done", status.report)
    }

    @Test
    fun aStepBackOrTheSameVersionIsNotOffered() {
        listOf("downgrade", "same").forEach {
            val status = statusOf(JSONObject("""{"plan":{"plan_id":"p","component":"server","version":"0.0.1","change":"$it"}}"""))
            assertFalse(it, status.plan!!.installable)
        }
    }
}
