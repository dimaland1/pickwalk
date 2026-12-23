package warehouse

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * A warehouse small enough to work out every result by hand:
 * 3 aisles, 3 m apart, 4 positions each, 1 m apart. The back corridor is therefore at 5 m.
 * One second per metre, ten per item, thirty per order.
 */
val tiny = Assumptions(
    aisles = 3,
    positionsPerAisle = 4,
    metresBetweenAisles = 3,
    metresBetweenPositions = 1,
    pickers = 1,
    timePerMetre = 1.seconds,
    timePerPick = 10.seconds,
    timePerOrder = 30.seconds,
    ordersPerHour = listOf(3),
    maxLinesPerOrder = 2,
    promisedWithin = 60.seconds,
)

/** 2 m there, 2 m back: 4 m, so 30 + 10 + 4 = 44 s of work. */
val near = Location(aisle = 1, position = 2)

/** 3 m along the front and 1 m up, twice: 8 m, so 30 + 10 + 8 = 48 s of work. */
val far = Location(aisle = 2, position = 1)

/** The parts of a trip worth checking in most tests. */
data class TripSummary(val picker: Int, val orders: List<Order>, val startedAt: Duration, val endedAt: Duration, val metres: Int)

fun Trip.summary() = TripSummary(picker, orders, startedAt, endedAt, metres)
