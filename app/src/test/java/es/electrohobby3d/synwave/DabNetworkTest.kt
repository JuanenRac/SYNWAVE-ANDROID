// =============================================================================
// SYNWAVE - DabNetworkTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Tests of the DAB network settings and external encoders: what is read, what is sent and when nothing is sent.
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

private const val NETWORK = """{"zmq_enabled":true,"watch_multiplex":false,"inputs":[{"subchannel":1,"address":"127.0.0.1","port":9201}],
"destinations":[{"id":1,"kind":"udp","address":"192.0.2.10","port":12000,"pft":true,"fec":2,"enabled":true},
{"id":2,"kind":"tcp","address":"192.0.2.11","port":12001,"pft":false,"fec":null,"enabled":false}]}"""

private fun stationsAnswer(switches: String) = """{"enabled":true,"switches":$switches,"report":{"channel":"12A",
"external_inputs":["zmq","udp","serial"],"network":$NETWORK,
"stations":[{"id":3,"name":"Mine","on_air":"external","external_encoder":"zmq:127.0.0.1:9201","alarms":[]}]}}"""

private class NetworkFake : StationApi(Http { _, _ -> null }) {
    var switches = """{"edit":true,"network":true}"""
    var chainAsked = 0
    val orders = mutableListOf<Pair<String, String>>()
    val commands = mutableListOf<Command>()

    override fun read(target: Target, bearer: String, route: String): Answered<Envelope> {
        val data = when (route) {
            "/api/v1/me" -> """{"actor":"e","role":"engineer","permissions":["read","configure"]}"""
            "/api/stations" -> stationsAnswer(switches)
            "/api/v1/dab/multiplex" -> {
                chainAsked++
                """{"enabled":true,"can_apply":true,"takes_network":true,"state":"rolled_back","detail":"port in use"}"""
            }
            "/api/v1/telemetry/dab" -> """{"channels":[],"chain":{"link":"ok","network":$NETWORK}}"""
            else -> "{}"
        }
        return Answered.Ok(Envelope(JSONObject(data), "boot"))
    }

    override fun send(target: Target, bearer: String, actor: String, command: Command): Answered<Envelope> {
        commands.add(command)
        return Answered.Ok(Envelope(JSONObject("{}"), "boot"))
    }

    override fun station(target: Target, bearer: String, route: String, body: String): Answered<Envelope> {
        orders.add(route to body)
        return Answered.Ok(Envelope(JSONObject("{}"), "boot"))
    }
}

class DabNetworkTest {
    private var now = 0L
    private val api = NetworkFake()
    private val net = netOf(JSONObject(NETWORK))!!

    private fun controller(vararg on: Feature): StationController {
        val controller = StationController(api, { it.run() }, { now }, {})
        controller.allows = { it in on }
        controller.use(Access(Target("https://192.168.1.2:443"), "t", true))
        controller.refresh(Data.STATIONS)
        return controller
    }

    @Test
    fun theSettingsAreReadAndWrittenAsTheServerHasThem() {
        assertTrue(net.zmqEnabled)
        assertEquals(2, net.destinations[0].fec)
        assertNull(net.destinations[1].fec)
        assertEquals(net, netOf(net.toJson(withInputs = true)))
        assertFalse(net.toJson(withInputs = false).has("inputs"))
        val tcp = net.copy(destinations = listOf(net.destinations[0].copy(tcp = true))).toJson(false).getJSONArray("destinations").getJSONObject(0)
        assertFalse(tcp.getBoolean("pft"))
        assertTrue(tcp.isNull("fec"))
        assertNull(netOf(null))
        assertEquals(3, net.freeDestination())
        assertTrue(NetSettings().turnsOff)
        assertFalse(net.turnsOff)
    }

    @Test
    fun whatWouldBeRefusedIsSaidBefore() {
        assertNull(netProblem(net))
        assertEquals(NetProblem.ZMQ, netProblem(net.copy(zmqEnabled = false)))
        assertEquals(NetProblem.SUBCHANNEL, netProblem(net.copy(inputs = listOf(NetInput(64, port = 1)))))
        assertEquals(NetProblem.SUBCHANNEL, netProblem(net.copy(inputs = listOf(NetInput(1, port = 1), NetInput(1, port = 2)))))
        assertEquals(NetProblem.REPEATED, netProblem(net.copy(inputs = listOf(NetInput(1, port = 1), NetInput(2, port = 1)))))
        assertEquals(NetProblem.ADDRESS, netProblem(net.copy(destinations = listOf(NetDestination(1, address = "010.0.0.1", port = 1)))))
        assertEquals(NetProblem.PORT, netProblem(net.copy(destinations = listOf(NetDestination(1, port = 65_536)))))
        assertEquals(NetProblem.FEC, netProblem(net.copy(destinations = listOf(NetDestination(1, port = 1, pft = true, fec = 6)))))
    }

    @Test
    fun anExternalEncoderIsReadOrTakenAsOff() {
        val external = externalOf("udp:192.0.2.1:9000")
        assertEquals(ExternalEncoder("udp", "192.0.2.1", 9000), external)
        assertEquals("udp:192.0.2.1:9000", external.literal())
        assertTrue(externalOf("").off)
        assertTrue(externalOf("serial:1:2").off)
        assertTrue(externalOf("zmq:127.0.0.1:x").off)
        assertEquals("", ExternalEncoder().literal())
        assertTrue(ExternalEncoder().valid)
        assertFalse(ExternalEncoder("zmq", "host", 1).valid)
        val view = stationsOf(JSONObject(stationsAnswer("{}")))
        assertEquals(listOf("zmq", "udp"), view.report!!.externalInputs)
        assertEquals("zmq:127.0.0.1:9201", view.report!!.stations[0].externalEncoder)
        assertEquals("external", view.report!!.stations[0].source)
        assertTrue(view.mayEdit && view.mayNetwork)
    }

    @Test
    fun theSwitchesOfThePhoneAreOffAsShippedAndNothingIsSent() {
        val saved = mutableMapOf<String, String>()
        val features = AppFeatures(object : KeyValueStore {
            override fun get(key: String) = saved[key]
            override fun put(key: String, value: String) {
                saved[key] = value
            }

            override fun remove(key: String) {
                saved.remove(key)
            }
        })
        listOf(Feature.STATION_NETWORK, Feature.EXTERNAL_ENCODER, Feature.CHAIN_NETWORK).forEach {
            assertFalse(features.on(it))
            features.set(it, true)
            assertTrue(features.on(it))
        }
        val controller = controller()
        controller.saveStationNetwork(net)
        controller.saveExternal(3, ExternalEncoder("zmq", "127.0.0.1", 9201))
        controller.saveChainNetwork(net)
        assertTrue(api.orders.isEmpty())
        assertTrue(api.commands.isEmpty())
    }

    @Test
    fun theOrdersCarryWhatTheServerTakes() {
        val controller = controller(Feature.STATION_NETWORK, Feature.EXTERNAL_ENCODER, Feature.CHAIN_NETWORK)
        controller.saveStationNetwork(net.copy(inputs = emptyList()))
        assertEquals("/api/stations/network", api.orders[0].first)
        assertFalse(JSONObject(api.orders[0].second).has("inputs"))
        assertEquals(2, JSONObject(api.orders[0].second).getJSONArray("destinations").length())
        controller.saveExternal(3, ExternalEncoder())
        assertEquals("/api/stations/3" to """{"external_encoder":""}""", api.orders[1])
        // A kind the service does not take, and a station that is not there.
        controller.saveExternal(3, ExternalEncoder("tcp", "127.0.0.1", 9000))
        controller.saveExternal(9, ExternalEncoder())
        assertEquals(2, api.orders.size)
        controller.saveChainNetwork(net)
        val command = api.commands.single()
        assertEquals("/api/v1/dab/multiplex", command.route)
        assertEquals("multiplex.apply", command.action)
        assertTrue(command.parameters!!.getBoolean("confirm"))
        assertEquals(1, command.parameters!!.getJSONObject("network").getJSONArray("inputs").length())
        assertFalse(command.parameters!!.has("multiplex"))
    }

    @Test
    fun aFunctionOffOnTheServerOnlyTakesSwitchingOff() {
        api.switches = """{"edit":false,"network":false}"""
        val controller = controller(Feature.STATION_NETWORK, Feature.EXTERNAL_ENCODER)
        controller.saveStationNetwork(net.copy(inputs = emptyList()))
        controller.saveExternal(3, ExternalEncoder())
        assertTrue(api.orders.isEmpty())
        controller.saveStationNetwork(NetSettings())
        assertEquals(1, api.orders.size)
    }

    @Test
    fun theChainIsReadLessOftenAndAnOldReadingIsNotChanged() {
        val controller = controller(Feature.CHAIN_NETWORK)
        val chain = controller.chain!!
        assertEquals("rolled_back", chain.state)
        assertEquals(net, chain.inUse)
        now = 1_000
        controller.refresh(Data.STATIONS)
        assertEquals(1, api.chainAsked)
        now = 3_000
        controller.refresh(Data.STATIONS)
        assertEquals(2, api.chainAsked)
        assertTrue(controller.canChangeChain())
        now = 60_000
        assertFalse(controller.canChangeChain())
        controller.use(null)
        assertNull(controller.chain)
    }

    @Test
    fun aLinkThatIsNotOkGivesNoSettingsInUse() {
        val said = JSONObject("""{"enabled":true,"can_apply":true,"takes_network":true}""")
        assertNull(chainNetworkOf(said, JSONObject("""{"chain":{"link":"stale","network":$NETWORK}}""")).inUse)
        assertNull(chainNetworkOf(said, null).inUse)
    }
}
