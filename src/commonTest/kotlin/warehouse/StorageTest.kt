package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration

class StorageTest {
    // 12 products, numbered aisle by aisle. Product 11 starts at the far end, aisle 3 position 4.
    private fun baskets(vararg products: List<Int>) = products.mapIndexed { i, it -> Basket(id = i + 1, arrivedAt = Duration.ZERO, products = it) }

    private val past = baskets(listOf(11), listOf(11), listOf(11), listOf(7), listOf(7), listOf(5))

    @Test
    fun `best sellers go to the positions nearest the station`() {
        // There and back: aisle 1 is 2, 4, 6, 8 m; aisle 2 starts at 8 m.
        val storage = StorageRule.NEAR_STATION.store(tiny, past)

        assertEquals(listOf(Location(1, 1), Location(1, 2), Location(1, 3)), listOf(11, 7, 5).map(storage::locationOf))
    }

    @Test
    fun `best sellers go to the front of every aisle`() {
        val storage = StorageRule.EVERY_AISLE.store(tiny, past)

        assertEquals(listOf(Location(1, 1), Location(2, 1), Location(3, 1)), listOf(11, 7, 5).map(storage::locationOf))
    }

    @Test
    fun `whatever the storage, every product has a place and customers ask for the same products`() {
        val assumptions = Assumptions(demand = Demand.FAVOURITES)
        val past = pastBaskets(assumptions)
        val baskets = generateBaskets(assumptions, seed = 1)
        for (rule in StorageRule.entries - StorageRule.IMPROVED) {
            val storage = rule.store(assumptions, past)
            val productAt = storage.locations.withIndex().associate { (product, location) -> location to product }

            assertEquals(360, productAt.size)
            assertEquals(baskets.map { it.products }, generateOrders(assumptions, seed = 1, storage).map { it.lines.map(productAt::getValue) })
        }
    }

    @Test
    fun `a fifth of the products make four fifths of the sales, and they are not neighbours`() {
        val sales = pastBaskets(Assumptions(demand = Demand.FAVOURITES)).flatMap { it.products }.groupingBy { it }.eachCount()
        val bestSellers = sales.entries.sortedByDescending { it.value }.take(72)

        assertEquals(81, bestSellers.sumOf { it.value } * 100 / sales.values.sum())
        assertTrue((0..<12).all { aisle -> bestSellers.count { it.key / 30 == aisle } in 1..12 })
    }

    @Test
    fun `the search brings the only product ever sold to the first position`() {
        val search = StorageSearch(tiny, baskets(listOf(11), listOf(11)))
        assertEquals(2 * 2 * (6 + 4), search.metres) // 6 m along the front, 4 m up, and back, twice

        search.trySwaps(1_000)

        assertEquals(Location(1, 1), search.storage.locationOf(11))
        assertEquals(2 * 2, search.metres)
    }

    @Test
    fun `the search measures the distance pickers really walk`() {
        for (oneWay in listOf(false, true)) {
            val assumptions = Assumptions(demand = Demand.FAVOURITES, aisleRules = AisleRules(oneWay = oneWay))
            val search = StorageSearch(assumptions, generateBaskets(assumptions, seed = 1))
            val before = search.metres
            search.trySwaps(2_000)

            val day = Method.ONE_AT_A_TIME.simulate(assumptions, generateOrders(assumptions, seed = 1, search.storage))
            assertEquals(day.trips.sumOf { it.metres }, search.metres)
            assertTrue(search.metres < before)
        }
    }

    @Test
    fun `two searches find the same storage`() {
        val assumptions = Assumptions(demand = Demand.FAVOURITES)
        val past = generateBaskets(assumptions, seed = 1)
        val (one, inTwoParts, shorter) = List(3) { StorageSearch(assumptions, past) }
        one.trySwaps(2_000)
        repeat(2) { inTwoParts.trySwaps(1_000) }
        shorter.trySwaps(1_000)

        assertEquals(one.storage.locations, inTwoParts.storage.locations)
        assertNotEquals(one.storage.locations, shorter.storage.locations)
    }
}
