package warehouse

import kotlin.math.abs
import kotlin.math.sign
import kotlin.time.Duration

/** Where a picker was at a given time. */
data class Moment(val time: Duration, val point: Point)

/** One item to fetch, and the order it belongs to. */
data class Item(val order: Order, val location: Location)

/** An item put in its box at a given time. */
data class Pick(val time: Duration, val item: Item)

/** What a picker sets out to do, step by step. It says nothing about time: the way may not be free. */
class Plan(private val warehouse: Warehouse, val start: Point) {
    sealed interface Step {
        /** Straight ahead, up to this point. */
        data class Move(val to: Point) : Step
        data class Fetch(val item: Item) : Step
        data class TakeBoxes(val count: Int) : Step
        data class HandOver(val count: Int) : Step
    }

    private val planned = mutableListOf<Step>()
    private var place = start

    val steps: List<Step> get() = planned

    fun takeBoxes(count: Int) { planned += Step.TakeBoxes(count) }

    fun handOver(count: Int) { planned += Step.HandOver(count) }

    fun goTo(destination: Point) {
        warehouse.path(place, destination).forEach { planned += Step.Move(it) }
        place = destination
    }

    fun fetch(item: Item) {
        goTo(warehouse.pointOf(item.location))
        planned += Step.Fetch(item)
    }
}

/** What a picker really did. Each action moves the picker's own clock forward by the time it takes. */
class Walk(private val assumptions: Assumptions, start: Point, startedAt: Duration) {
    private val moments = mutableListOf(Moment(startedAt, start))
    private val picked = mutableListOf<Pick>()

    val path: List<Moment> get() = moments
    val picks: List<Pick> get() = picked
    val now: Duration get() = moments.last().time
    val place: Point get() = moments.last().point

    var metres = 0
        private set
    var deliveredAt: Duration? = null
        private set

    /** Half of the time per order goes into taking the boxes, the other half into handing them over. */
    fun takeBoxes(count: Int) = standUntil(now + assumptions.timePerOrder * count / 2)

    fun handOver(count: Int) {
        standUntil(now + assumptions.timePerOrder * count / 2)
        deliveredAt = now
    }

    fun fetch(item: Item) {
        standUntil(now + assumptions.timePerPick)
        picked += Pick(now, item)
    }

    fun standUntil(time: Duration) {
        if (time > now) moments += Moment(time, place)
    }

    fun moveTo(point: Point) {
        val length = abs(point.x - place.x) + abs(point.y - place.y)
        val arrival = Moment(now + assumptions.timePerMetre * length, point)
        metres += length
        if (isStillGoingTowards(point)) moments.removeLast()
        moments += arrival
    }

    /** One straight line is kept as one line, even when it was walked metre by metre. */
    private fun isStillGoingTowards(point: Point): Boolean {
        if (moments.size < 2) return false
        val before = moments[moments.size - 2].point
        return place != before && direction(before, place) == direction(place, point)
    }

    private fun direction(from: Point, to: Point) = Point((to.x - from.x).sign, (to.y - from.y).sign)
}
