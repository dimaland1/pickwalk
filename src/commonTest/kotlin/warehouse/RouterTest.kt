package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration

class RouterTest {
    private fun items(vararg places: Location) = Order(id = 1, arrivedAt = Duration.ZERO, lines = places.toList()).items()

    private fun randomItems(random: SeededRandom, assumptions: Assumptions, count: Int): List<Item> {
        val places = mutableSetOf<Location>()
        while (places.size < count) places += Location(1 + random.nextInt(assumptions.aisles), 1 + random.nextInt(assumptions.positionsPerAisle))
        return items(*places.toTypedArray())
    }

    private fun <T> permutations(list: List<T>): List<List<T>> =
        if (list.isEmpty()) listOf(list) else list.flatMap { first -> permutations(list - first).map { listOf(first) + it } }

    private fun metres(warehouse: Warehouse, from: Point, items: List<Item>, to: Point) =
        (listOf(from) + items.map { warehouse.pointOf(it.location) } + to).zipWithNext(warehouse::distance).sum()

    @Test
    fun `the shortest route goes in by both ends to skip a wide gap`() {
        // Aisles 1 and 3 are walked through, 5 m each. Aisle 2 has an item at each end: 1 m in and
        // out by the front, the same by the back. With 6 m along each corridor, that makes 26 m.
        val warehouse = Warehouse(tiny)
        val station = warehouse.packingStation
        val items = items(Location(1, 2), Location(1, 3), Location(2, 1), Location(2, 4), Location(3, 2), Location(3, 3))

        assertEquals(26, metres(warehouse, station, ShortestTour(warehouse, items).route, station))
        assertEquals(28, metres(warehouse, station, warehouse.route(items), station))
    }

    @Test
    fun `no other order of the items is shorter`() {
        val random = SeededRandom(seed = 1)
        val building = tiny.copy(aisles = 4, positionsPerAisle = 6, route = RouteRule.SHORTEST)
        for (oneWay in listOf(false, true)) {
            val assumptions = building.copy(aisleRules = AisleRules(oneWay = oneWay))
            val warehouse = Warehouse(assumptions)
            val router = Router(assumptions, warehouse)
            repeat(60) { round ->
                val items = randomItems(random, assumptions, count = 1 + round % 6)
                val to = if (round % 2 == 0) warehouse.packingStation else warehouse.frontOf(aisle = 3)
                val from = if (round % 4 < 2) warehouse.packingStation else warehouse.frontOf(aisle = 4)
                val route = router.route(items, from, to)

                assertEquals(items.toSet(), route.toSet())
                assertEquals(items.size, route.size)
                assertEquals(permutations(items).minOf { metres(warehouse, from, it, to) }, metres(warehouse, from, route, to), "$items")
            }
        }
    }

    @Test
    fun `with many items, two different methods find the same length`() {
        val random = SeededRandom(seed = 2)
        val assumptions = Assumptions()
        val warehouse = Warehouse(assumptions)
        val station = warehouse.packingStation
        repeat(40) {
            val items = randomItems(random, assumptions, count = 11)
            val tour = ShortestTour(warehouse, items)

            assertEquals(items.toSet(), tour.route.toSet())
            assertEquals(tour.metres, metres(warehouse, station, tour.route, station))
            assertEquals(tour.metres, metres(warehouse, station, shortestOrder(station, items.map { listOf(it) }, station, warehouse), station))
            assertTrue(tour.metres <= metres(warehouse, station, warehouse.route(items), station))
        }
    }
}
