package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds

class SimulationTest {
    private val simulation = Simulation()
    private val log = mutableListOf<String>()

    private fun write(event: String) { log += "$event at ${simulation.now}" }

    @Test
    fun `events are handled in time order and the clock jumps to each of them`() {
        simulation.schedule(50.seconds) { write("second") }
        simulation.schedule(3.seconds) { write("first") }

        simulation.run()

        assertEquals(listOf("first at 3s", "second at 50s"), log)
    }

    @Test
    fun `events at the same instant are handled in the order they were scheduled`() {
        (1..20).forEach { simulation.schedule(5.seconds) { write("event $it") } }

        simulation.run()

        assertEquals((1..20).map { "event $it at 5s" }, log)
    }

    @Test
    fun `an event can schedule another one`() {
        simulation.schedule(10.seconds) {
            write("leave")
            simulation.schedule(simulation.now + 7.seconds) { write("return") }
        }

        simulation.run()

        assertEquals(listOf("leave at 10s", "return at 17s"), log)
    }

    @Test
    fun `nothing can be scheduled in the past`() {
        simulation.schedule(10.seconds) {
            assertFailsWith<IllegalArgumentException> { simulation.schedule(9.seconds) { write("too late") } }
        }

        simulation.run()
    }
}
