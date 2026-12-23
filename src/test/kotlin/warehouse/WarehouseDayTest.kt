package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class WarehouseDayTest {
    private val first = Order(id = 1, arrivedAt = 0.seconds, lines = listOf(near)) // 44 s of work
    private val second = Order(id = 2, arrivedAt = 10.seconds, lines = listOf(far)) // 48 s of work

    private fun run(vararg orders: Order, pickers: Int = 1, ordersPerTrip: Int = 1) =
        WarehouseDay(tiny.copy(pickers = pickers), orders.toList(), ordersPerTrip).run()

    @Test
    fun `with one picker the second order waits for the first to be finished`() {
        val day = run(first, second)

        assertEquals(
            listOf(
                TripSummary(picker = 1, listOf(first), startedAt = 0.seconds, endedAt = 44.seconds, metres = 4),
                TripSummary(picker = 1, listOf(second), startedAt = 44.seconds, endedAt = 92.seconds, metres = 8),
            ),
            day.trips.map { it.summary() },
        )
        assertEquals(PickedOrder(second, startedAt = 44.seconds, readyAt = 92.seconds), day.pickedOrders[1])
        assertEquals(34.seconds, day.pickedOrders[1].waited)
        assertEquals(82.seconds, day.pickedOrders[1].leadTime)
    }

    @Test
    fun `with two pickers the second order starts at once`() {
        val day = run(first, second, pickers = 2)

        assertEquals(TripSummary(picker = 2, listOf(second), startedAt = 10.seconds, endedAt = 58.seconds, metres = 8), day.trips[1].summary())
    }

    @Test
    fun `an order arriving just as the picker returns goes behind those already waiting`() {
        val third = Order(id = 3, arrivedAt = 44.seconds, lines = listOf(near))

        val day = run(first, second, third)

        assertEquals(listOf(1, 2, 3), day.pickedOrders.map { it.order.id })
        assertEquals(92.seconds, day.pickedOrders[2].startedAt)
    }

    @Test
    fun `an idle picker waits for the next order`() {
        val late = Order(id = 2, arrivedAt = 100.seconds, lines = listOf(near))

        val day = run(first, late)

        assertEquals(PickedOrder(late, startedAt = 100.seconds, readyAt = 144.seconds), day.pickedOrders[1])
    }

    @Test
    fun `orders picked together share one trip and are ready together`() {
        val third = Order(id = 3, arrivedAt = 20.seconds, lines = listOf(near))

        val day = run(first, second, third, ordersPerTrip = 2)

        // The picker leaves at once with order 1 alone, then takes the two that arrived meanwhile.
        // 2 m to order 3's item, 6 m by the front to order 2's, 4 m home: 12 m.
        // Two orders and two items: 2 x 30 + 2 x 10 + 12 = 92 s, from 44 to 136.
        assertEquals(TripSummary(picker = 1, listOf(second, third), startedAt = 44.seconds, endedAt = 136.seconds, metres = 12), day.trips[1].summary())
        assertEquals(listOf(44.seconds, 136.seconds, 136.seconds), day.pickedOrders.map { it.readyAt })
    }

    @Test
    fun `a trip takes no more orders than allowed, oldest first`() {
        val third = Order(id = 3, arrivedAt = 20.seconds, lines = listOf(near))
        val fourth = Order(id = 4, arrivedAt = 30.seconds, lines = listOf(near))

        val day = run(first, second, third, fourth, ordersPerTrip = 2)

        assertEquals(listOf(listOf(1), listOf(2, 3), listOf(4)), day.trips.map { trip -> trip.orders.map { it.id } })
    }
}
