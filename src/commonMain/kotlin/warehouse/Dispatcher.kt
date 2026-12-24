package warehouse

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What an order is worth to the [Dispatcher]. One that just arrived and can be on time is worth 1. */
data class DispatcherSettings(
    /** Added little by little as the promised time runs out. */
    val urgency: Double = 1.0,

    /** Added for each item above the usual number. Without it, big orders always leave late: they take longer. */
    val perItem: Double = 0.2,
)

/**
 * Decides which orders leave together by comparing possible trips.
 *
 * Each trip gets a score: what its orders are worth, for each hour of work. The best one leaves.
 * An order that is already late starts again from almost nothing, and is worth as much as the most
 * urgent of the others when it reaches [Assumptions.longestWait]. That alone would still leave some
 * of them behind. So one rule comes first: whatever leaves, the others must still be able to leave
 * within [Assumptions.longestWait].
 */
class Dispatcher(private val assumptions: Assumptions, private val router: Router) : Chooser {
    private val settings = assumptions.dispatcher
    private val usualItems = (1 + assumptions.maxLinesPerOrder) / 2.0

    /** How long a trip lasts, learned from those already sent. */
    private var usualTrip = 10.minutes

    /** When each picker should be back. */
    private val backAt = MutableList(assumptions.pickers) { Duration.ZERO }

    override fun choose(situation: Situation): Choice {
        val now = situation.now
        backAt[situation.picker - 1] = now + usualTrip

        val (hopeful, late) = situation.waiting.partition { now - it.arrivedAt + SHORT_TRIP <= assumptions.promisedWithin }
        val candidates = hopeful.take(HOPEFUL_LOOKED_AT) + late.take(LATE_LOOKED_AT)
        val trips = (hopeful.take(HOPEFUL_STARTS) + late.take(LATE_STARTS)).map { fill(it, candidates, situation) }
        val best = trips.filter { trip -> !leavesTooLate(situation.waiting.filter { it !in trip.orders }, situation) }
            .maxByOrNull { it.score }
            ?.let { improve(it, candidates, situation) }
            ?: option(situation.waiting.take(situation.ordersPerTrip), now) // too late whatever leaves: the oldest first

        backAt[situation.picker - 1] = now + best.lasts
        usualTrip = (usualTrip * 9 + best.lasts) / 10
        return Choice(best.orders, considered = listOf(best) + trips.filter { it.orders.toSet() != best.orders.toSet() }.distinctBy { it.orders.toSet() })
    }

    /** Adds orders one by one: the one that gives the best score, or the oldest if it cannot wait for the next trip. */
    private fun fill(start: Order, candidates: List<Order>, situation: Situation): Option {
        var trip = option(listOf(start), situation.now)
        while (trip.orders.size < situation.ordersPerTrip) {
            val left = situation.waiting.filter { it !in trip.orders }
            if (left.isEmpty()) break
            trip = if (leavesTooLate(left, situation)) option(trip.orders + left.first(), situation.now)
            else candidates.filter { it !in trip.orders }.map { option(trip.orders + it, situation.now) }.maxByOrNull { it.score } ?: break
        }
        return trip
    }

    /** Exchanges an order of the trip for one left behind, as long as the score rises and nobody would wait too long. */
    private fun improve(trip: Option, candidates: List<Order>, situation: Situation): Option {
        var best = trip
        repeat(EXCHANGES) {
            best = best.orders.flatMap { out -> candidates.filter { it !in best.orders }.map { best.orders - out + it } }
                .map { option(it, situation.now) }
                .filter { it.score > best.score }
                .sortedByDescending { it.score }
                .firstOrNull { better -> !leavesTooLate(situation.waiting.filter { it !in better.orders }, situation) }
                ?: return best
        }
        return best
    }

    /** Whether one of these orders would wait too long, if they all left from the next trip on, oldest first. */
    private fun leavesTooLate(left: List<Order>, situation: Situation): Boolean {
        val free = backAt.map { maxOf(it, situation.now) }.toMutableList()
        for (first in left.indices step situation.ordersPerTrip) {
            val next = free.indices.minBy { free[it] }
            if (free[next] - left[first].arrivedAt > assumptions.longestWait - MARGIN) return true
            free[next] += usualTrip
        }
        return false
    }

    private fun option(orders: List<Order>, now: Duration): Option {
        val lasts = assumptions.timePerMetre * router.metres(orders) +
            assumptions.timePerPick * orders.sumOf { it.lines.size } + assumptions.timePerOrder * orders.size
        val worth = orders.sumOf { order ->
            val waited = now - order.arrivedAt
            val isOnTime = now + lasts - order.arrivedAt <= assumptions.promisedWithin
            if (isOnTime) 1 + settings.urgency * (waited / assumptions.promisedWithin) + settings.perItem * (order.lines.size - usualItems)
            else (1 + settings.urgency) * (waited / assumptions.longestWait)
        }
        return Option(orders, lasts, worth / (lasts / 1.hours))
    }
}

/** How many waiting orders are tried as the start of a trip, and how many are looked at to fill it, oldest first. */
private const val HOPEFUL_STARTS = 8
private const val LATE_STARTS = 2
private const val HOPEFUL_LOOKED_AT = 26
private const val LATE_LOOKED_AT = 14
private const val EXCHANGES = 4

/** Hardly any trip is shorter: an order with less time left than this is as good as late. */
private val SHORT_TRIP = 135.seconds

/** Old orders leave this long before the limit, because trips do not last exactly as planned. */
private val MARGIN = 2.minutes
