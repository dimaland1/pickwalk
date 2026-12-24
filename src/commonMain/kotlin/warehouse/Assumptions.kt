package warehouse

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Every number the simulation depends on, in one place.
 *
 * These are invented, plausible values. None of them was measured in a real warehouse or comes
 * from a real company. Change them here to simulate another warehouse.
 */
data class Assumptions(
    // The building
    val aisles: Int = 12,
    val positionsPerAisle: Int = 30,
    val metresBetweenAisles: Int = 3,
    val metresBetweenPositions: Int = 1,
    val aisleRules: AisleRules = AisleRules(),
    val metresBetweenPickers: Int = 2, // one person and their cart, where nobody can pass

    // The people
    val pickers: Int = 4,
    val pickersPerZone: Int = 1, // when pickers keep to a zone
    val timePerMetre: Duration = 800.milliseconds, // 1.25 m/s, a calm walk with a cart
    val timePerPick: Duration = 10.seconds, // find the item, take it, scan it
    val timePerOrder: Duration = 30.seconds, // half to take an empty box, half to hand it over
    val ordersPerBatch: Int = 4, // boxes on the cart, when orders are picked together
    val route: RouteRule = RouteRule.S_SHAPE,
    val batching: Batching = Batching.OLDEST,
    val dispatcher: DispatcherSettings = DispatcherSettings(),
    val longestWait: Duration = 45.minutes, // the dispatcher must not leave an order waiting longer

    // The orders
    val openingHour: Int = 8,
    val ordersPerHour: List<Int> = listOf(40, 60, 80, 110, 90, 60, 60, 40),
    val maxLinesPerOrder: Int = 5,
    val demand: Demand = Demand.EQUAL,
    val promisedWithin: Duration = 15.minutes,
) {
    init {
        require(aisles > 0 && positionsPerAisle > 0) { "The warehouse needs at least one shelf position" }
        require(aisles > 1 || !aisleRules.oneWay) { "With a single one-way aisle, nobody could come back" }
        require(pickers > 0) { "Nobody would pick the orders" }
        require(pickersPerZone > 0) { "Every zone needs a picker" }
        require(maxLinesPerOrder in 1..products) { "An order cannot have more lines than there are products" }
    }

    /** One product for each position. */
    val products: Int get() = aisles * positionsPerAisle

    /** The same warehouse with more or fewer orders in every hour. */
    fun withOrders(percent: Int) = copy(ordersPerHour = ordersPerHour.map { it * percent / 100 })
}
