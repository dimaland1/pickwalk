package warehouse

import kotlin.math.abs

/** A place on the floor, in metres. The front corridor is at y = 0. */
data class Point(val x: Int, val y: Int)

/** Where one product is stored. Aisles and positions are numbered from 1; position 1 is nearest the front. */
data class Location(val aisle: Int, val position: Int)

/**
 * Parallel aisles joined by a front corridor and a back corridor.
 *
 *     ───────────── back corridor
 *      │   │   │
 *      │   │   │    aisles, shelves on both sides
 *      │   │   │
 *     ─P─────────── front corridor
 *
 * P is the packing station, in front of aisle 1. Finished orders are brought there.
 */
class Warehouse(private val assumptions: Assumptions) {
    val packingStation = frontOf(aisle = 1)

    /** How far the back corridor is from the front one. */
    val backCorridor = (assumptions.positionsPerAisle + 1) * assumptions.metresBetweenPositions

    private val oneWay = assumptions.aisleRules.oneWay

    /** The spot in the front corridor facing an aisle. */
    fun frontOf(aisle: Int) = Point((aisle - 1) * assumptions.metresBetweenAisles, 0)

    fun pointOf(location: Location) = Point(
        x = frontOf(location.aisle).x,
        y = location.position * assumptions.metresBetweenPositions,
    )

    fun aisleAt(point: Point): Int = 1 + point.x / assumptions.metresBetweenAisles

    fun isInCorridor(point: Point) = point.y == 0 || point.y == backCorridor

    /**
     * The shortest allowed way between two points, as the corners to go through, ending at [to].
     * Shelves cannot be crossed: changing aisle means using the front or the back corridor.
     */
    fun path(from: Point, to: Point): List<Point> {
        if (from == to || from.x == to.x && isAllowed(aisleAt(from), goingUp = to.y > from.y)) return listOf(to)
        val corners = if (oneWay) oneWayCorners(from, to) else {
            val viaFront = from.y + to.y
            val viaBack = (backCorridor - from.y) + (backCorridor - to.y)
            val corridor = if (viaFront <= viaBack) 0 else backCorridor
            listOf(Point(from.x, corridor), Point(to.x, corridor))
        }
        return (corners + to).distinct() - from
    }

    /** With one-way aisles, there is one way out of an aisle and one way in. It may take another aisle to join them. */
    private fun oneWayCorners(from: Point, to: Point): List<Point> {
        val out = if (isInCorridor(from)) from.y else if (goesUp(aisleAt(from))) backCorridor else 0
        val into = if (isInCorridor(to)) to.y else if (goesUp(aisleAt(to))) 0 else backCorridor
        val crossing = if (out == into) emptyList() else {
            val x = (1..assumptions.aisles).filter { goesUp(it) == (into > out) }
                .map { frontOf(it).x }
                .minBy { abs(it - from.x) + abs(it - to.x) }
            listOf(Point(x, out), Point(x, into))
        }
        return listOf(Point(from.x, out)) + crossing + Point(to.x, into)
    }

    private fun goesUp(aisle: Int) = aisle % 2 == 1

    private fun isAllowed(aisle: Int, goingUp: Boolean) = !oneWay || goingUp == goesUp(aisle)

    fun distance(from: Point, to: Point): Int =
        (listOf(from) + path(from, to)).zipWithNext { a, b -> abs(a.x - b.x) + abs(a.y - b.y) }.sum()

    /**
     * The order in which a picker fetches the items: aisle by aisle, going up the first one, down
     * the next, and so on. This S-shape is easy to follow but is not always the shortest route.
     * In one-way aisles, the items come in the direction of the aisle.
     * [farAisleFirst] starts from the aisle farthest from the packing station.
     */
    fun route(items: List<Item>, farAisleFirst: Boolean = false): List<Item> =
        items.groupBy { it.location.aisle }
            .toSortedMap(if (farAisleFirst) reverseOrder() else naturalOrder())
            .entries
            .flatMapIndexed { index, (aisle, sameAisle) ->
                val goingUp = if (oneWay) goesUp(aisle) else index % 2 == 0
                if (goingUp) sameAisle.sortedBy { it.location.position } else sameAisle.sortedByDescending { it.location.position }
            }
}
