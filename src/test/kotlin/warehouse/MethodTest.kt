package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MethodTest {
    private val assumptions = Assumptions()
    private val orders = generateOrders(assumptions, seed = 1)

    @Test
    fun `whatever the method, no order is lost and nobody is in two places at once`() {
        Method.entries.forEach { method ->
            val day = method.simulate(assumptions, orders)

            assertEquals(orders, day.pickedOrders.map { it.order }.sortedBy { it.id }, "$method")
            day.trips.groupBy { it.picker }.values.forEach { trips ->
                trips.zipWithNext().forEach { (trip, next) -> assertTrue(next.startedAt >= trip.endedAt, "$method") }
            }
        }
    }

    @Test
    fun `seed 1 always gives the same distance`() {
        // Recomputed by a separate program that shares no code with this one.
        val metres = Method.entries.associateWith { method -> method.simulate(assumptions, orders).trips.sumOf { it.metres } }

        assertEquals(mapOf(Method.ONE_AT_A_TIME to 63_614, Method.BATCHES to 56_338, Method.ZONES to 73_020), metres)
    }
}
