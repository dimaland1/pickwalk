package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class DayReportTest {
    // One picker: order 1 runs 0-44 s, order 2 waits 34 s and runs 44-92 s, order 3 runs 100-144 s.
    private val picked = WarehouseDay(
        tiny,
        listOf(
            Order(id = 1, arrivedAt = 0.seconds, lines = listOf(near)),
            Order(id = 2, arrivedAt = 10.seconds, lines = listOf(far)),
            Order(id = 3, arrivedAt = 100.seconds, lines = listOf(near)),
        ),
    ).run()

    @Test
    fun `the figures match the ones worked out by hand`() {
        val report = DayReport(tiny, picked)

        assertEquals(3, report.orders)
        assertEquals(3, report.lines)
        assertEquals(4 + 8 + 4, report.metres)
        assertEquals(2, report.onTime) // ready after 44, 82 and 44 s, promised within 60
        assertEquals(34.seconds / 3, report.averageWait)
        assertEquals(34.seconds, report.longestWait)
        assertEquals(144.seconds, report.lastOrderReadyAt)
        assertEquals((44 + 48 + 44) / 3600.0, report.busyShare) // present for the whole opening hour
    }

    @Test
    fun `an order ready exactly at the promised time is on time`() {
        assertEquals(3, DayReport(tiny.copy(promisedWithin = 82.seconds), picked).onTime)
        assertEquals(2, DayReport(tiny.copy(promisedWithin = 81.seconds), picked).onTime)
    }

    @Test
    fun `pickers who stay after closing count as present`() {
        // Opening lasts no time at all, so the picker is there for 144 s and works 136 of them.
        assertEquals(136 / 144.0, DayReport(tiny.copy(ordersPerHour = emptyList()), picked).busyShare)
    }

    @Test
    fun `seed 1 always gives exactly these figures`() {
        val assumptions = Assumptions()
        val report = DayReport(assumptions, WarehouseDay(assumptions, generateOrders(assumptions, seed = 1)).run())

        // Recomputed once by a separate program that shares no code with this one.
        // If a change moves these numbers, it changed the model: check that it was on purpose.
        assertEquals(540, report.orders)
        assertEquals(1646, report.lines)
        assertEquals(63_614, report.metres)
        assertEquals(532, report.onTime)
        assertEquals(747_418.milliseconds, report.longestWait)
        assertEquals(28_870_126.milliseconds, report.lastOrderReadyAt)
    }
}
