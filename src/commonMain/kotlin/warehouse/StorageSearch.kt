package warehouse

/**
 * Looks for a better storage by trial and error: swap two products, walk the [past] orders again,
 * and undo the swap if they got longer. It starts from products stored as numbered, and is not
 * told that best sellers should be near the station.
 *
 * Each order is walked alone, in S-shape. A swap only changes the orders that contain one of the two products,
 * so only those are measured again.
 */
class StorageSearch(assumptions: Assumptions, past: List<Basket>) {
    private val positions = assumptions.positionsPerAisle
    private val oneWay = assumptions.aisleRules.oneWay
    private val random = SeededRandom(seed = 1)

    // Places are numbered like the products: aisle 1 first, from front to back. The station comes last.
    private val station = assumptions.products
    private val placeOf = IntArray(assumptions.products) { it }
    private val distances: Array<IntArray>

    private val orders = past.map { it.products.toIntArray() }
    private val ordersWith: List<List<Int>>
    private val lengths: IntArray
    private val stops = IntArray(assumptions.maxLinesPerOrder)

    /** The metres walked for all the past orders, with the storage found so far. */
    var metres: Int
        private set

    val storage: Storage get() = Storage(placeOf.map { Location(aisle = 1 + it / positions, position = 1 + it % positions) })

    init {
        val warehouse = Warehouse(assumptions)
        val points = Storage.asNumbered(assumptions).locations.map(warehouse::pointOf) + warehouse.packingStation
        distances = Array(points.size) { from -> IntArray(points.size) { to -> warehouse.distance(points[from], points[to]) } }

        ordersWith = List(assumptions.products) { mutableListOf<Int>() }
            .also { lists -> orders.forEachIndexed { index, products -> products.forEach { lists[it] += index } } }
        lengths = IntArray(orders.size) { length(orders[it]) }
        metres = lengths.sum()
    }

    fun trySwaps(count: Int) = repeat(count) {
        val a = random.nextInt(placeOf.size)
        val b = random.nextInt(placeOf.size)
        swap(a, b)
        val changed = ordersWith[a] + ordersWith[b].filter { a !in orders[it] }
        val change = changed.sumOf { length(orders[it]) - lengths[it] }
        if (change > 0) {
            swap(a, b)
        } else {
            changed.forEach { lengths[it] = length(orders[it]) }
            metres += change
        }
    }

    private fun swap(a: Int, b: Int) {
        val moved = placeOf[a]
        placeOf[a] = placeOf[b]
        placeOf[b] = moved
    }

    /** The same route as [Warehouse.route], written for speed: it is measured millions of times. */
    private fun length(products: IntArray): Int {
        products.forEachIndexed { index, product -> insertStop(placeOf[product], count = index) }
        var metres = 0
        var here = station
        var goingUp = true
        var first = 0
        while (first < products.size) {
            val aisle = stops[first] / positions
            var last = first
            while (last + 1 < products.size && stops[last + 1] / positions == aisle) last++

            if (oneWay) goingUp = aisle % 2 == 0 // counted from 0 here: aisle 1 goes up
            val enter = if (goingUp) stops[first] else stops[last]
            val leave = if (goingUp) stops[last] else stops[first]
            metres += distances[here][enter] + distances[enter][leave]
            here = leave
            goingUp = !goingUp
            first = last + 1
        }
        return metres + distances[here][station]
    }

    /** Keeps the first [count] stops sorted by place, which also sorts them by aisle. */
    private fun insertStop(place: Int, count: Int) {
        var i = count
        while (i > 0 && stops[i - 1] > place) {
            stops[i] = stops[i - 1]
            i--
        }
        stops[i] = place
    }

    companion object {
        /** Four times as many only save another 0.2 m per order on new days. */
        const val ENOUGH_SWAPS = 100_000
    }
}
