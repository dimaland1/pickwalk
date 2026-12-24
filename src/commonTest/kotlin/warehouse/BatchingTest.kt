package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

class BatchingTest {
    private val router = Router(tiny, Warehouse(tiny))

    private fun choose(batching: Batching, waiting: List<Order>, count: Int) =
        batching.chooser(tiny, router).choose(Situation(now = 10.seconds, picker = 1, waiting, count)).orders

    private fun order(id: Int, aisle: Int, position: Int) = Order(id, arrivedAt = id.seconds, lines = listOf(Location(aisle, position)))

    private val oldest = order(1, aisle = 1, position = 3)
    private val farAway = order(2, aisle = 3, position = 4)
    private val nextToIt = order(3, aisle = 1, position = 4)

    @Test
    fun `the oldest order goes first, then the closest one`() {
        val waiting = listOf(oldest, farAway, nextToIt)

        assertEquals(listOf(oldest, farAway), choose(Batching.OLDEST, waiting, 2))
        // 6 m for the oldest alone, 8 m with the one next to it, 22 m with the one far away (5 + 6 + 5 + 6).
        assertEquals(listOf(oldest, nextToIt), choose(Batching.NEARBY, waiting, 2))
        assertEquals(listOf(6, 8, 22), listOf(listOf(oldest), listOf(oldest, nextToIt), listOf(oldest, farAway)).map(router::metres))
    }

    @Test
    fun `with room for everybody, nothing changes`() {
        assertEquals(listOf(oldest, farAway), choose(Batching.NEARBY, listOf(oldest, farAway), 4))
    }

    @Test
    fun `no order is forgotten, even when far more arrive than can be picked`() {
        val assumptions = Assumptions(ordersPerHour = List(3) { 200 }, route = RouteRule.SHORTEST, batching = Batching.NEARBY)
        val orders = generateOrders(assumptions, seed = 1)
        val day = Method.BATCHES.simulate(assumptions, orders)

        assertEquals(orders, day.pickedOrders.map { it.order }.sortedBy { it.id })
        assertTrue(day.pickedOrders.maxOf { it.readyAt } > 4.hours)
        // Each trip takes the oldest order waiting at that time.
        val stillWaiting = orders.map { it.id }.toMutableSet()
        day.trips.sortedBy { it.startedAt }.forEach { trip ->
            assertEquals(stillWaiting.min(), trip.orders.first().id)
            stillWaiting -= trip.orders.map { it.id }.toSet()
        }
    }
}
