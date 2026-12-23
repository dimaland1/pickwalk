package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class WalkTest {
    private val warehouse = Warehouse(tiny)

    private fun walk(plan: Plan): Walk {
        val simulation = Simulation()
        lateinit var done: Walk
        simulation.schedule(100.seconds) { Traffic(warehouse, tiny, simulation).send(plan) { done = it } }
        simulation.run()
        return done
    }

    @Test
    fun `a walk remembers where the picker was and when`() {
        val item = Item(Order(id = 1, arrivedAt = 0.seconds, lines = listOf(far)), far)
        val plan = Plan(warehouse, start = warehouse.packingStation)
        plan.takeBoxes(1)
        plan.fetch(item)
        plan.goTo(warehouse.packingStation)
        plan.handOver(1)

        val walk = walk(plan)

        // 15 s to take the box, 3 m along the front, 1 m up the aisle, 10 s to pick, and back.
        assertEquals(
            listOf(
                Moment(100.seconds, Point(0, 0)),
                Moment(115.seconds, Point(0, 0)),
                Moment(118.seconds, Point(3, 0)),
                Moment(119.seconds, Point(3, 1)),
                Moment(129.seconds, Point(3, 1)),
                Moment(130.seconds, Point(3, 0)),
                Moment(133.seconds, Point(0, 0)),
                Moment(148.seconds, Point(0, 0)),
            ),
            walk.path,
        )
        assertEquals(listOf(Pick(129.seconds, item)), walk.picks)
        assertEquals(148.seconds, walk.deliveredAt)
        assertEquals(8, walk.metres)
    }

    @Test
    fun `a trip through three aisles adds up every leg`() {
        val locations = listOf(Location(1, 1), Location(1, 3), Location(2, 2), Location(2, 4), Location(3, 1))
        val plan = Plan(warehouse, start = warehouse.packingStation)
        warehouse.route(Order(id = 1, arrivedAt = 0.seconds, lines = locations).items()).forEach(plan::fetch)
        plan.goTo(warehouse.packingStation)

        // station to 1-1: 1, to 1-3: 2, to 2-4 by the back: 6, to 2-2: 2, to 3-1 by the front: 6, home: 7
        assertEquals(1 + 2 + 6 + 2 + 6 + 7, walk(plan).metres)
    }
}
