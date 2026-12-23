package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class WarehouseDayTest {
    private val first = Order(id = 1, arrivedAt = 0.seconds, lines = listOf(near)) // 44 s of work
    private val second = Order(id = 2, arrivedAt = 10.seconds, lines = listOf(far)) // 48 s of work

    @Test
    fun `with one picker the second order waits for the first to be finished`() {
        val picked = WarehouseDay(tiny, listOf(first, second)).run()

        assertEquals(
            listOf(
                PickedOrder(first, picker = 1, startedAt = 0.seconds, readyAt = 44.seconds, metres = 4),
                PickedOrder(second, picker = 1, startedAt = 44.seconds, readyAt = 92.seconds, metres = 8),
            ),
            picked,
        )
        assertEquals(34.seconds, picked[1].waited)
        assertEquals(82.seconds, picked[1].leadTime)
    }

    @Test
    fun `with two pickers the second order starts at once`() {
        val picked = WarehouseDay(tiny.copy(pickers = 2), listOf(first, second)).run()

        assertEquals(PickedOrder(second, picker = 2, startedAt = 10.seconds, readyAt = 58.seconds, metres = 8), picked[1])
    }

    @Test
    fun `an order arriving just as the picker returns goes behind those already waiting`() {
        val third = Order(id = 3, arrivedAt = 44.seconds, lines = listOf(near))

        val picked = WarehouseDay(tiny, listOf(first, second, third)).run()

        assertEquals(listOf(1, 2, 3), picked.map { it.order.id })
        assertEquals(92.seconds, picked[2].startedAt)
    }

    @Test
    fun `an idle picker waits for the next order`() {
        val late = Order(id = 2, arrivedAt = 100.seconds, lines = listOf(near))

        val picked = WarehouseDay(tiny, listOf(first, late)).run()

        assertEquals(100.seconds, picked[1].startedAt)
        assertEquals(144.seconds, picked[1].readyAt)
    }

    @Test
    fun `over a full day no order is lost and nobody is in two places at once`() {
        val assumptions = Assumptions()
        val orders = generateOrders(assumptions, seed = 1)

        val picked = WarehouseDay(assumptions, orders).run()

        assertEquals(orders, picked.map { it.order }.sortedBy { it.id })
        picked.groupBy { it.picker }.values.forEach { trips ->
            trips.zipWithNext().forEach { (trip, next) -> assertTrue(next.startedAt >= trip.readyAt) }
        }
    }
}
