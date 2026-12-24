package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class DispatcherTest {
    /** Picking one near item takes 44 s: 30 s for the order, 10 s for the item, 4 m to walk. */
    private val assumptions = tiny.copy(pickers = 1, promisedWithin = 5.minutes, longestWait = 20.minutes)

    private fun order(id: Int, arrivedAt: Duration) = Order(id, arrivedAt, lines = listOf(near))

    private fun choose(now: Duration, vararg waiting: Order, count: Int = 1): Choice =
        Dispatcher(assumptions, Router(assumptions, Warehouse(assumptions))).choose(Situation(now, picker = 1, waiting.toList(), count))

    @Test
    fun `an order that can still be on time goes before one that is already late`() {
        val late = order(1, arrivedAt = 0.minutes)
        val hopeful = order(2, arrivedAt = 5.minutes)

        assertEquals(listOf(hopeful), choose(now = 7.minutes, late, hopeful).orders)
    }

    @Test
    fun `between two orders that can be on time, the one with the least time left goes first`() {
        assertEquals(1, choose(now = 2.minutes, order(1, 0.minutes), order(2, 1.minutes)).orders.single().id)
    }

    @Test
    fun `an order that could not wait for the next trip leaves now, even if it is late`() {
        // The picker would be back at 27 min, at least for all the dispatcher knows. The limit is 20 min.
        val old = order(1, arrivedAt = 0.minutes)
        val hopeful = order(2, arrivedAt = 16.minutes)

        assertEquals(listOf(old), choose(now = 17.minutes, old, hopeful).orders)
    }

    @Test
    fun `every trip compared is reported, the chosen one first`() {
        val choice = choose(now = 2.minutes, order(1, 0.minutes), order(2, 1.minutes))

        assertEquals(listOf(listOf(1), listOf(2)), choice.considered.map { trip -> trip.orders.map { it.id } })
        assertEquals(44.seconds, choice.considered.first().lasts)
    }

    @Test
    fun `with room for everybody, everybody leaves`() {
        assertEquals(setOf(1, 2), choose(now = 2.minutes, order(1, 0.minutes), order(2, 1.minutes), count = 4).orders.map { it.id }.toSet())
    }

    @Test
    fun `on a very busy day, more orders are on time and nobody waits beyond the limit`() {
        val busy = Assumptions(ordersPerHour = Assumptions().ordersPerHour.map { it * 3 / 2 }, route = RouteRule.SHORTEST)
        val orders = generateOrders(busy, seed = 1)
        val (nearby, dispatcher) = listOf(Batching.NEARBY, Batching.DISPATCHER).map {
            Method.BATCHES.simulate(busy.copy(batching = it), orders)
        }

        assertEquals(orders, dispatcher.pickedOrders.map { it.order }.sortedBy { it.id })
        assertTrue(DayReport(busy, dispatcher).onTime > DayReport(busy, nearby).onTime)
        assertTrue(DayReport(busy, dispatcher).longestWait <= busy.longestWait)
    }

    @Test
    fun `it decides without knowing the orders still to come`() {
        val busy = Assumptions(ordersPerHour = listOf(120, 120), batching = Batching.DISPATCHER)
        val orders = generateOrders(busy, seed = 1)
        val noon = 60.minutes
        val (whole, cut) = listOf(orders, orders.filter { it.arrivedAt <= noon }).map { list ->
            Method.BATCHES.simulate(busy, list).trips.filter { it.startedAt <= noon }.map { trip -> trip.orders.map { it.id } }
        }

        assertEquals(cut, whole)
    }

    @Test
    fun `self tuning keeps a change only if it helps on the days that are over`() {
        val busy = Assumptions(ordersPerHour = listOf(130, 130), route = RouteRule.SHORTEST)
        val days = (1L..4L).map { generateOrders(busy, it) }
        val careless = DispatcherSettings(perItem = 0.0)
        val tuning = SelfTuning(busy, Method.BATCHES, start = careless)
        days.forEach(tuning::learnFrom)
        fun onTime(settings: DispatcherSettings) = days.sumOf {
            DayReport(busy, Method.BATCHES.simulate(busy.copy(batching = Batching.DISPATCHER, dispatcher = settings), it)).onTime
        }

        assertTrue(onTime(tuning.settings) >= onTime(careless))
    }
}
