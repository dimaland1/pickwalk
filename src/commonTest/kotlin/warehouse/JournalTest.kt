package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class JournalTest {
    /** One picker, one order at a time: 44 s for the first order, then 48 s for the second, which waited 34 s. */
    private val orders = listOf(
        Order(id = 1, arrivedAt = 0.seconds, lines = listOf(near)),
        Order(id = 2, arrivedAt = 10.seconds, lines = listOf(far)),
    )
    private val day = PlayedDay(seed = 7, Method.ONE_AT_A_TIME, Method.ONE_AT_A_TIME.simulate(tiny.copy(pickers = 1), orders))
    private val files = Journal(tiny.copy(pickers = 1), listOf(day)).files().mapValues { (_, text) -> text.trimEnd().lines() }

    @Test
    fun `each order and each trip has its row`() {
        assertEquals(
            listOf("7,one_at_a_time,1,08:00:00,08:00:00,08:00:44,1,1,0,44,yes", "7,one_at_a_time,2,08:00:10,08:00:44,08:01:32,1,1,34,82,no"),
            files.getValue("orders.csv").drop(1),
        )
        assertEquals(
            listOf("7,one_at_a_time,1,1,08:00:00,08:00:44,08:00:44,1,1,1,4,44,0", "7,one_at_a_time,2,1,08:00:44,08:01:32,08:01:32,1,2,1,8,48,0"),
            files.getValue("trips.csv").drop(1),
        )
        assertEquals(listOf("7,one_at_a_time,08:00:00,2,1,17,34,2,12"), files.getValue("hours.csv").drop(1))
    }

    @Test
    fun `every row has as many values as there are columns`() {
        val assumptions = Assumptions(batching = Batching.DISPATCHER)
        val generated = generateOrders(assumptions, seed = 1)
        val journal = Journal(assumptions, Method.entries.map { PlayedDay(1, it, it.simulate(assumptions, generated)) })

        for ((name, text) in journal.files()) {
            val rows = text.trimEnd().lines()
            assertEquals(setOf(rows.first().split(",").size), rows.map { it.split(",").size }.toSet(), name)
        }
        assertEquals(1 + 3 * generated.size, journal.files().getValue("orders.csv").trimEnd().lines().size)
    }
}
