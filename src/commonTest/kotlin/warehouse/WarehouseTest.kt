package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration

class WarehouseTest {
    private val warehouse = Warehouse(tiny)

    private fun distance(from: Location, to: Location) = warehouse.distance(warehouse.pointOf(from), warehouse.pointOf(to))

    @Test
    fun `within an aisle the picker walks straight`() {
        assertEquals(3, distance(Location(2, 1), Location(2, 4)))
    }

    @Test
    fun `between aisles the picker takes the front corridor when it is closer`() {
        // 1 m down + 3 m across + 2 m up. By the back it would be 4 + 3 + 3 = 10.
        assertEquals(6, distance(Location(1, 1), Location(2, 2)))
    }

    @Test
    fun `between aisles the picker takes the back corridor when it is closer`() {
        // 1 m up + 3 m across + 2 m down. By the front it would be 4 + 3 + 3 = 10.
        assertEquals(6, distance(Location(1, 4), Location(2, 3)))
    }

    @Test
    fun `the path goes through the corners of the corridor`() {
        assertEquals(listOf(Point(0, 0), Point(3, 0), Point(3, 2)), warehouse.path(Point(0, 1), Point(3, 2)))
        assertEquals(listOf(Point(3, 0), Point(3, 2)), warehouse.path(warehouse.packingStation, Point(3, 2)))
    }

    @Test
    fun `the route goes up one aisle and down the next, skipping aisles with nothing to pick`() {
        val order = Order(id = 1, arrivedAt = Duration.ZERO, lines = listOf(Location(3, 1), Location(1, 3), Location(3, 4), Location(1, 1)))

        val route = warehouse.route(order.items()).map { it.location }

        assertEquals(listOf(Location(1, 1), Location(1, 3), Location(3, 4), Location(3, 1)), route)
    }
}
