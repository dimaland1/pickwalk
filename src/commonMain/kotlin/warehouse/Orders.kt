package warehouse

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/** One customer order. [arrivedAt] is the time since opening; each line is one item to fetch. */
data class Order(val id: Int, val arrivedAt: Duration, val lines: List<Location>) {
    fun items(): List<Item> = lines.map { Item(this, it) }
}

/** What a customer asked for, before knowing where it is kept. Products are numbered from 0. */
data class Basket(val id: Int, val arrivedAt: Duration, val products: List<Int>)

/**
 * The orders of one day, for a building where products are kept as [storage] says. The same [seed]
 * always gives the same orders. With another storage, customers still ask for the same products.
 */
fun generateOrders(assumptions: Assumptions, seed: Long, storage: Storage = Storage.asNumbered(assumptions)): List<Order> =
    generateBaskets(assumptions, seed).map { Order(it.id, it.arrivedAt, lines = it.products.map(storage::locationOf)) }

/**
 * Invents what customers ask for in one day.
 *
 * The number of orders in each hour is fixed by the assumptions; the seed decides at which moment
 * of the hour they arrive and what they contain.
 */
fun generateBaskets(assumptions: Assumptions, seed: Long): List<Basket> {
    val random = SeededRandom(seed)
    val drawProduct = assumptions.demand.of(assumptions)
    val arrivals = assumptions.ordersPerHour.flatMapIndexed { hour, count ->
        List(count) { hour.hours + random.nextInt(MILLISECONDS_PER_HOUR).milliseconds }
    }
    return arrivals.sorted().mapIndexed { index, arrivedAt ->
        val count = 1 + random.nextInt(assumptions.maxLinesPerOrder)
        val products = mutableSetOf<Int>() // a set: the same product is not picked twice for one order
        while (products.size < count) products += drawProduct(random)
        Basket(id = index + 1, arrivedAt = arrivedAt, products = products.toList())
    }
}

private const val MILLISECONDS_PER_HOUR = 3_600_000
