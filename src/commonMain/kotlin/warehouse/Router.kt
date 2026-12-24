package warehouse

/** How a picker decides in which order to fetch the items of a trip. */
enum class RouteRule {
    /** Up one aisle, down the next. Easy to follow without thinking. */
    S_SHAPE,

    /** The shortest route there is. Someone has to compute it for the picker. */
    SHORTEST,
}

/** Gives pickers their route, following the rule in the assumptions. */
class Router(private val assumptions: Assumptions, private val warehouse: Warehouse) {
    private val station = warehouse.packingStation
    private val metresByAisles = mutableMapOf<Set<Int>, Int>()

    /** The items in the order to fetch them, on the way from one point to another. */
    fun route(items: List<Item>, from: Point = station, to: Point = station): List<Item> = when {
        assumptions.route == RouteRule.S_SHAPE -> warehouse.route(items, farAisleFirst = from != station)
        // In a one-way aisle, everything is taken in a single passage: only the order of the aisles is left to choose.
        assumptions.aisleRules.oneWay ->
            shortestOrder(from, warehouse.route(items).groupBy { it.location.aisle }.values.toList(), to, warehouse)
        from == station && to == station -> ShortestTour(warehouse, items).route
        else -> shortestOrder(from, items.map { listOf(it) }, to, warehouse)
    }

    /** The metres walked to fetch these orders in one trip from the station. */
    fun metres(orders: List<Order>): Int {
        val items = orders.flatMap { it.items() }
        if (!assumptions.aisleRules.oneWay) return metresOf(items)
        // One-way aisles are always walked to the end: the shelves do not matter, only the aisles.
        return metresByAisles.getOrPut(items.map { it.location.aisle }.toSet()) { metresOf(items) }
    }

    private fun metresOf(items: List<Item>): Int {
        if (assumptions.route == RouteRule.SHORTEST && !assumptions.aisleRules.oneWay) return ShortestTour(warehouse, items).metres
        val stops = route(items).map { warehouse.pointOf(it.location) }
        return (listOf(station) + stops + station).zipWithNext(warehouse::distance).sum()
    }
}

/**
 * The shortest way to make all these [stops], each one a few items taken in a fixed order.
 *
 * To know the best way to have made some stops and be at one of them, it is enough to know the best
 * ways to have made one stop fewer. So it starts from single stops and adds them one at a time.
 * The work doubles with every stop: this is only for a few of them.
 */
internal fun shortestOrder(from: Point, stops: List<List<Item>>, to: Point, warehouse: Warehouse): List<Item> {
    val enter = stops.map { warehouse.pointOf(it.first().location) }
    val leave = stops.map { warehouse.pointOf(it.last().location) }
    val between = leave.map { a -> enter.map { b -> warehouse.distance(a, b) } }

    // A set of stops is a number: bit i says whether stop i was made. best[set][last] is in metres.
    val sets = 1 shl stops.size
    val best = Array(sets) { IntArray(stops.size) { UNREACHED } }
    val before = Array(sets) { IntArray(stops.size) { -1 } }
    for (i in stops.indices) best[1 shl i][i] = warehouse.distance(from, enter[i])
    for (made in 1..<sets) for (last in stops.indices) {
        if (best[made][last] == UNREACHED) continue
        for (next in stops.indices) {
            if (made and (1 shl next) != 0) continue
            val metres = best[made][last] + between[last][next]
            val then = made or (1 shl next)
            if (metres < best[then][next]) {
                best[then][next] = metres
                before[then][next] = last
            }
        }
    }

    // Walk back from the best last stop.
    val order = mutableListOf<Int>()
    var made = sets - 1
    var last = stops.indices.minBy { best[made][it] + warehouse.distance(leave[it], to) }
    while (last >= 0) {
        order += last
        val previous = before[made][last]
        made -= 1 shl last
        last = previous
    }
    return order.reversed().flatMap { stops[it] }
}

private const val UNREACHED = Int.MAX_VALUE
