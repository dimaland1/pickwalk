package warehouse

import java.util.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/** One customer order. [arrivedAt] is the time since opening; each line is one item to fetch. */
data class Order(val id: Int, val arrivedAt: Duration, val lines: List<Location>) {
    fun items(): List<Item> = lines.map { Item(this, it) }
}

/**
 * Invents the orders of one day. The same [seed] always gives the same orders.
 *
 * The number of orders in each hour is fixed by the assumptions; the seed decides at which moment
 * of the hour they arrive and what they contain. Every product is equally likely.
 *
 * This uses java.util.Random because its algorithm is part of its specification. Kotlin's own
 * Random is allowed to give different numbers for the same seed in a future version.
 */
fun generateOrders(assumptions: Assumptions, seed: Long): List<Order> {
    val random = Random(seed)
    val arrivals = assumptions.ordersPerHour.flatMapIndexed { hour, count ->
        List(count) { hour.hours + random.nextInt(MILLISECONDS_PER_HOUR).milliseconds }
    }
    return arrivals.sorted().mapIndexed { index, arrivedAt ->
        Order(id = index + 1, arrivedAt = arrivedAt, lines = randomLines(assumptions, random))
    }
}

private fun randomLines(assumptions: Assumptions, random: Random): List<Location> {
    val count = 1 + random.nextInt(assumptions.maxLinesPerOrder)
    val lines = mutableSetOf<Location>() // a set: the same product is not picked twice for one order
    while (lines.size < count) {
        lines += Location(
            aisle = 1 + random.nextInt(assumptions.aisles),
            position = 1 + random.nextInt(assumptions.positionsPerAisle),
        )
    }
    return lines.toList()
}

private const val MILLISECONDS_PER_HOUR = 3_600_000
