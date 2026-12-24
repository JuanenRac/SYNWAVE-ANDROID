// =============================================================================
// SYNWAVE - AirTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Arm, go on air and stop: nothing by itself, nothing twice, and stop whatever else is going on. All simulated.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

private const val ARMED = """"arm":{"arm_id":"a-1","summary_digest":"sha256:11","expires_at":"2030-01-01T00:00:45Z",
    "summary":{"destination":"LOAD","warnings":["W"]}}"""

private class AirApi(var permissions: String = """["read","inhibit","arm","transmit"]""") : StationApi(Http { _, _ -> null }) {
    val sent = mutableListOf<Command>()
    var state = "DISARMED_READY"
    var armed = true
    var lostAt: String? = null
    var answer: Answered<Envelope> = Answered.Ok(Envelope(JSONObject("""{"resource":{}}"""), "boot"))

    override fun read(target: Target, bearer: String, route: String): Answered<Envelope> {
        val data = when (route) {
            "/api/v1/me" -> """{"actor":"maria","role":"operator","permissions":$permissions}"""
            "/api/v1/capabilities" -> """{"arm":$armed}"""
            "/api/v1/system" -> {
                val arm = if (state == "ARMED_MUTED") ",$ARMED" else ""
                val reference = lostAt?.let { ""","reference":{"source":"NONE","lost_at":"$it"}""" }.orEmpty()
                """{"config_generation":4,"simulated":true,"transmitter":{"state":"STOPPED","canonical_state":"$state"$arm$reference}}"""
            }
            else -> "{}"
        }
        return Answered.Ok(Envelope(JSONObject(data), "boot"))
    }

    override fun send(target: Target, bearer: String, actor: String, command: Command): Answered<Envelope> {
        sent.add(command)
        return answer
    }

    val actions: List<String> get() = sent.map { it.action }
}

/** Runs what it is given only when told to, so that an order can be left on its way. */
private class Later : Executor {
    val waiting = ArrayDeque<Runnable>()
    var hold = false
    override fun execute(command: Runnable) {
        if (hold) waiting.add(command) else command.run()
    }
}

class AirTest {
    private var now = 0L
    private val work = Later()

    private fun controller(api: AirApi, signedIn: Boolean = true): StationController {
        val controller = StationController(api, work, { now }, {})
        controller.use(Access(Target("https://192.168.1.2:443"), "t", signedIn))
        controller.refresh(Data.BROADCAST)
        return controller
    }

    private fun watching(api: AirApi, signedIn: Boolean = true): StationController {
        val controller = StationController(api, work, { now }, {})
        controller.use(Access(Target("https://192.168.1.2:443"), "t", signedIn))
        controller.watchAir()
        return controller
    }

    @Test
    fun theStopButtonIsOnEveryScreenWhileArmedOrOnAir() {
        for (state in listOf("ARMED_MUTED", "TX_ACTIVE")) {
            val api = AirApi().apply { this.state = state }
            val controller = watching(api)
            Page.entries.forEach { assertTrue("$state $it", controller.stopOn(it)) }
            api.state = "DISARMED_READY"
            controller.watchAir()
            assertEquals(listOf(Page.BROADCAST), Page.entries.filter { controller.stopOn(it) })
            assertTrue(api.sent.isEmpty())
        }
    }

    @Test
    fun aStopFromAnyScreenNeedsNothingElse() {
        val api = AirApi().apply { state = "TX_ACTIVE" }
        val controller = watching(api)
        controller.stopEmission()
        assertEquals(listOf("transmitter.stop"), api.actions)
    }

    @Test
    fun stoppingWithAQuestionOpenAnswersItWithNoAndOnlyStops() {
        val api = AirApi().apply { state = "TX_ACTIVE" }
        val controller = watching(api)
        var refused = 0
        controller.stopInsteadOf { refused++ }
        assertEquals(1, refused)
        assertEquals(listOf("transmitter.stop"), api.actions)
    }

    @Test
    fun withoutThePermissionNoOtherScreenShowsTheButton() {
        val viewer = AirApi("""["read"]""").apply { state = "TX_ACTIVE" }
        val looking = watching(viewer)
        assertTrue(looking.air.live)
        assertFalse(looking.stopOn(Page.MORE))
        assertFalse(looking.stopOn(Page.HELP))
        // On the pages of the station it stays, disabled, saying what is needed.
        assertTrue(looking.stopOn(Page.STATUS))
        // A typed token only reads: nothing is asked for the button.
        val typed = watching(AirApi().apply { state = "TX_ACTIVE" }, signedIn = false)
        assertFalse(typed.air.live)
        assertFalse(typed.stopOn(Page.MORE))
    }

    @Test
    fun anAuditorIsNotAskedForTheTransmitter() {
        val api = AirApi("""["audit"]""").apply { state = "TX_ACTIVE" }
        val controller = watching(api)
        controller.watchAir()
        assertFalse(controller.air.live)
        assertFalse(controller.stopOn(Page.MORE))
    }

    @Test
    fun readingSendsNothing() {
        val api = AirApi().apply { state = "ARMED_MUTED" }
        val controller = controller(api)
        repeat(3) { controller.refresh(Data.BROADCAST) }
        assertTrue(api.sent.isEmpty())
        assertEquals("a-1", controller.air.arming?.id)
        assertTrue(controller.air.live)
    }

    @Test
    fun armSaysWhatWasReadAndActivateWhatWasShown() {
        val api = AirApi()
        val controller = controller(api)
        controller.requestArm(Destination.LOAD)
        val arm = api.sent.single()
        assertEquals("/api/v1/transmitter/arm-request", arm.route)
        assertEquals(4, arm.parameters!!.getInt("config_generation"))
        assertEquals("boot", arm.parameters!!.getString("boot_id"))
        assertEquals("LOAD", arm.parameters!!.getString("destination"))
        api.state = "ARMED_MUTED"
        controller.refresh(Data.BROADCAST)
        val shown = controller.air.arming!!
        controller.requestActivate(shown.copy(digest = "sha256:00"))
        assertEquals(listOf("transmitter.arm"), api.actions)
        controller.requestActivate(shown)
        assertEquals(listOf("transmitter.arm", "transmitter.activate"), api.actions)
        assertEquals("a-1", api.sent.last().parameters!!.getString("arm_id"))
        assertEquals("sha256:11", api.sent.last().parameters!!.getString("summary_digest"))
    }

    @Test
    fun anOrderWithoutAnswerStaysUnconfirmedAndIsNotSentAgain() {
        val api = AirApi().apply { answer = Answered.None(Lost.UNREACHABLE) }
        val controller = controller(api)
        controller.requestArm(Destination.LOAD)
        repeat(5) { controller.refresh(Data.BROADCAST) }
        assertEquals(Phase.UNCONFIRMED, controller.lastOrder?.phase)
        assertEquals(listOf("transmitter.arm"), api.actions)
    }

    @Test
    fun aRefusalIsShownWithItsReason() {
        val api = AirApi().apply { answer = Answered.Refused("LOCAL_ONLY") }
        val controller = controller(api)
        controller.requestArm(Destination.ANTENNA)
        assertEquals(AirOrder(OrderKind.ARM, Phase.REFUSED, "LOCAL_ONLY"), controller.lastOrder)
    }

    @Test
    fun anOldReadingArmsNothingButStillStops() {
        val api = AirApi().apply { state = "ARMED_MUTED" }
        val controller = controller(api)
        val shown = controller.air.arming!!
        now += STALE_AFTER_MS + 1
        api.state = "DISARMED_READY"
        controller.requestActivate(shown)
        controller.requestArm(Destination.LOAD)
        assertTrue(api.sent.isEmpty())
        controller.stopEmission()
        assertEquals("/api/v1/transmitter/stop", api.sent.single().route)
        assertNull(controller.stopPhase)
    }

    @Test
    fun theTimeWithoutAReferenceIsRenewedOnlyWhileItIsLostAndByWhoMayArm() {
        val kept = AirApi()
        controller(kept).apply { refresh(Data.STATION) }.renewHoldover()
        assertTrue(kept.sent.isEmpty())
        val lost = AirApi().apply { lostAt = "2030-01-01T00:00:00Z" }
        controller(lost).apply { refresh(Data.STATION) }.renewHoldover()
        val sent = lost.sent.single()
        assertEquals("/api/v1/clock/holdover/renew", sent.route)
        assertEquals("holdover.renew", sent.action)
        assertEquals("clock", sent.target)
        assertTrue(sent.parameters!!.getBoolean("confirm"))
        val viewer = AirApi("""["read"]""").apply { lostAt = "2030-01-01T00:00:00Z" }
        controller(viewer).apply { refresh(Data.STATION) }.renewHoldover()
        assertTrue(viewer.sent.isEmpty())
    }

    @Test
    fun switchedOffOrWithoutPermissionNothingIsArmed() {
        val off = AirApi().apply { armed = false }
        controller(off).requestArm(Destination.LOAD)
        assertTrue(off.sent.isEmpty())
        val engineer = AirApi("""["read","inhibit"]""")
        val controller = controller(engineer)
        controller.requestArm(Destination.LOAD)
        controller.stopEmission()
        assertEquals(listOf("transmitter.stop"), engineer.actions)
        val viewer = AirApi("""["read"]""")
        val looking = controller(viewer)
        assertFalse(looking.mayStop)
        looking.stopEmission()
        val typed = controller(viewer, signedIn = false)
        assertFalse(typed.mayStop)
        typed.stopEmission()
        assertTrue(viewer.sent.isEmpty())
    }

    @Test
    fun aStopThatOvertakesAnOrderIsAskedAgain() {
        val api = AirApi()
        val controller = controller(api)
        work.hold = true
        controller.requestArm(Destination.LOAD)
        assertEquals(Phase.REQUESTED, controller.lastOrder?.phase)
        assertFalse(controller.canArm())
        controller.stopEmission()
        assertEquals(Phase.REQUESTED, controller.stopPhase)
        val arm = work.waiting.removeFirst()
        val stop = work.waiting.removeFirst()
        work.hold = false
        stop.run()
        arm.run()
        assertEquals(listOf("transmitter.stop", "transmitter.arm", "transmitter.stop"), api.actions)
    }

    @Test
    fun aConfirmationTheStateNoLongerShowsIsNotRepeated() {
        fun view(state: String, kind: String) =
            airOf(JSONObject("""{"canonical_state":"$state","tx_request":{"kind":"$kind","status":"CONFIRMED"}}"""), "b").order?.phase
        assertEquals(Phase.CONFIRMED, view("ARMED_MUTED", "arm"))
        assertEquals(Phase.CONFIRMED, view("TX_ACTIVE", "activate"))
        assertEquals(Phase.UNCONFIRMED, view("DISARMED_READY", "arm"))
        assertEquals(Phase.UNCONFIRMED, view("ARMED_MUTED", "activate"))
        assertNull(airOf(JSONObject("""{"canonical_state":"DISARMED_READY",$ARMED}"""), "b").arming)
    }
}
