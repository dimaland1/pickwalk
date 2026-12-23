package warehouse

import kotlin.math.abs
import kotlin.math.min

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
 * P is the packing station, in front of aisle 1. Every trip starts and ends there.
 */
class Warehouse(private val assumptions: Assumptions) {
    val packingStation = frontOf(aisle = 1)

    private val backCorridor = (assumptions.positionsPerAisle + 1) * assumptions.metresBetweenPositions

    /** The spot in the front corridor facing an aisle. */
    fun frontOf(aisle: Int) = Point((aisle - 1) * assumptions.metresBetweenAisles, 0)

    fun pointOf(location: Location) = Point(
        x = frontOf(location.aisle).x,
        y = location.position * assumptions.metresBetweenPositions,
    )

    /** Shortest walk between two points. Shelves cannot be crossed: changing aisle means using a corridor. */
    fun distance(from: Point, to: Point): Int {
        if (from.x == to.x) return abs(from.y - to.y)
        val viaFront = from.y + to.y
        val viaBack = (backCorridor - from.y) + (backCorridor - to.y)
        return abs(from.x - to.x) + min(viaFront, viaBack)
    }

    /**
     * The order in which a picker visits the shelves: aisle by aisle, going up the first one, down
     * the next, and so on. This S-shape is easy to follow but is not always the shortest route.
     * [farAisleFirst] starts from the aisle farthest from the packing station.
     */
    fun route(locations: List<Location>, farAisleFirst: Boolean = false): List<Location> =
        locations.groupBy { it.aisle }
            .toSortedMap(if (farAisleFirst) reverseOrder() else naturalOrder())
            .values
            .flatMapIndexed { index, sameAisle ->
                if (index % 2 == 0) sameAisle.sortedBy { it.position } else sameAisle.sortedByDescending { it.position }
            }

    /** Metres walked to visit all these locations, from the packing station and back to it. */
    fun tripDistance(locations: List<Location>): Int =
        walk(listOf(packingStation) + route(locations).map(::pointOf) + packingStation)

    /** Metres walked to go through all these points in this order. */
    fun walk(points: List<Point>): Int = points.zipWithNext(::distance).sum()
}
