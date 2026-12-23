package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/**
 * The tiny warehouse with three pickers: one aisle each. The handover points are in front of the
 * aisles, 3 m apart, and the packing station is in front of aisle 1.
 */
class ZonedDayTest {
    private fun run(vararg orders: Order) = ZonedDay(tiny.copy(pickers = 3), orders.toList()).run()

    @Test
    fun `an order in a single zone goes straight to the packing station`() {
        val order = Order(id = 1, arrivedAt = 0.seconds, lines = listOf(far))

        val day = run(order)

        // From aisle 2: 1 m up, 1 m down, 3 m to the station: 30 + 10 + 5 = 45 s. Then 3 m back.
        assertEquals(listOf(PickedOrder(order, startedAt = 0.seconds, readyAt = 45.seconds)), day.pickedOrders)
        assertEquals(listOf(TripSummary(picker = 2, listOf(order), startedAt = 0.seconds, endedAt = 48.seconds, metres = 8)), day.trips.map { it.summary() })
    }

    @Test
    fun `an order in two zones starts in the far one and is handed over`() {
        val order = Order(id = 1, arrivedAt = 0.seconds, lines = listOf(near, Location(aisle = 3, position = 1)))

        val day = run(order)

        // Picker 3: 1 up, 1 down, 6 to zone 1, delivered at 30 + 10 + 8 = 48 s, back 6 m later.
        // Picker 1: 2 up, 2 down, already at the station: 30 + 10 + 4 = 44 s more.
        assertEquals(
            listOf(
                TripSummary(picker = 3, listOf(order), startedAt = 0.seconds, endedAt = 54.seconds, metres = 14),
                TripSummary(picker = 1, listOf(order), startedAt = 48.seconds, endedAt = 92.seconds, metres = 4),
            ),
            day.trips.map { it.summary() },
        )
        assertEquals(listOf(PickedOrder(order, startedAt = 0.seconds, readyAt = 92.seconds)), day.pickedOrders)
    }

    @Test
    fun `an order waits for its own picker even when the others are free`() {
        val first = Order(id = 1, arrivedAt = 0.seconds, lines = listOf(far))
        val second = Order(id = 2, arrivedAt = 10.seconds, lines = listOf(far))

        val day = run(first, second)

        assertEquals(listOf(0.seconds, 48.seconds), day.pickedOrders.map { it.startedAt })
    }
}
