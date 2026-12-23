package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals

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
    fun `the route goes up one aisle and down the next, skipping aisles with nothing to pick`() {
        val route = warehouse.route(listOf(Location(3, 1), Location(1, 3), Location(3, 4), Location(1, 1)))

        assertEquals(listOf(Location(1, 1), Location(1, 3), Location(3, 4), Location(3, 1)), route)
    }

    @Test
    fun `a trip starts and ends at the packing station`() {
        assertEquals(4, warehouse.tripDistance(listOf(near)))
        assertEquals(8, warehouse.tripDistance(listOf(far)))
    }

    @Test
    fun `a trip through three aisles adds up every leg`() {
        val locations = listOf(Location(1, 1), Location(1, 3), Location(2, 2), Location(2, 4), Location(3, 1))

        // station to 1-1: 1, to 1-3: 2, to 2-4 by the back: 6, to 2-2: 2, to 3-1 by the front: 6, home: 7
        assertEquals(1 + 2 + 6 + 2 + 6 + 7, warehouse.tripDistance(locations))
    }
}
