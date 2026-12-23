package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds

class SimulationTest {
    private val simulation = Simulation<String>()

    @Test
    fun `events are handled in time order and the clock jumps to each of them`() {
        simulation.schedule(50.seconds, "second")
        simulation.schedule(3.seconds, "first")
        val log = mutableListOf<String>()

        simulation.run { log += "$it at ${simulation.now}" }

        assertEquals(listOf("first at 3s", "second at 50s"), log)
    }

    @Test
    fun `events at the same instant are handled in the order they were scheduled`() {
        val names = (1..20).map { "event $it" }
        names.forEach { simulation.schedule(5.seconds, it) }
        val handled = mutableListOf<String>()

        simulation.run { handled += it }

        assertEquals(names, handled)
    }

    @Test
    fun `an event can schedule another one`() {
        simulation.schedule(10.seconds, "leave")
        val log = mutableListOf<String>()

        simulation.run { event ->
            log += "$event at ${simulation.now}"
            if (event == "leave") simulation.schedule(simulation.now + 7.seconds, "return")
        }

        assertEquals(listOf("leave at 10s", "return at 17s"), log)
    }

    @Test
    fun `nothing can be scheduled in the past`() {
        simulation.schedule(10.seconds, "now")

        simulation.run {
            assertFailsWith<IllegalArgumentException> { simulation.schedule(9.seconds, "too late") }
        }
    }
}
