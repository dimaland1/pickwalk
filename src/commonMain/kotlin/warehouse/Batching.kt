package warehouse

import kotlin.time.Duration

/** Which waiting orders a picker takes together, when there are more than the cart can hold. */
enum class Batching {
    /** The oldest ones. */
    OLDEST,

    /** The oldest one, then those that lengthen its route the least. */
    NEARBY,

    /** Weighs several possible trips each time, see [Dispatcher]. */
    DISPATCHER;

    fun chooser(assumptions: Assumptions, router: Router): Chooser = when (this) {
        OLDEST -> Chooser { Choice(it.waiting.take(it.ordersPerTrip)) }
        NEARBY -> Chooser { Choice(nearby(it.waiting.take(ORDERS_LOOKED_AT), it.ordersPerTrip, router)) }
        DISPATCHER -> Dispatcher(assumptions, router)
    }

    /** Every trip starts with the oldest order, so none can be passed over forever. */
    private fun nearby(waiting: List<Order>, count: Int, router: Router): List<Order> {
        if (waiting.size <= count) return waiting
        val taken = mutableListOf(waiting.first())
        val left = waiting.drop(1).toMutableList()
        while (taken.size < count && left.isNotEmpty()) {
            val closest = left.minBy { router.metres(taken + it) }
            taken += closest
            left -= closest
        }
        return taken
    }
}

/** What is known when a picker is free. The orders still to come are not. [waiting] starts with the oldest. */
class Situation(val now: Duration, val picker: Int, val waiting: List<Order>, val ordersPerTrip: Int)

/** The orders to take, and the trips that were compared, this one included. */
class Choice(val orders: List<Order>, val considered: List<Option> = emptyList())

/** A trip that could start now. [score] is what it is worth for each hour of work. */
class Option(val orders: List<Order>, val lasts: Duration, val score: Double)

fun interface Chooser {
    fun choose(situation: Situation): Choice
}

/** Looking further would find closer orders, but pass over the old ones more often. */
private const val ORDERS_LOOKED_AT = 20
