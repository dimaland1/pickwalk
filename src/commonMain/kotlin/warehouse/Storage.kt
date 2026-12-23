package warehouse

/** Where each product is kept: product p is at locations[p]. */
class Storage(val locations: List<Location>) {
    init {
        require(locations.toSet().size == locations.size) { "Two products cannot share a position" }
    }

    fun locationOf(product: Int): Location = locations[product]

    companion object {
        /** Product 0 at the first position of aisle 1, product 1 at the next one, whatever they sell. */
        fun asNumbered(assumptions: Assumptions) = Storage(
            (1..assumptions.aisles).flatMap { aisle -> (1..assumptions.positionsPerAisle).map { Location(aisle, it) } },
        )
    }
}

/** The ways of storing the products that can be compared. */
enum class StorageRule(val label: String) {
    SCATTERED("Scattered"),
    NEAR_STATION("Near the station"),
    EVERY_AISLE("Front of every aisle"),
    IMPROVED("Improved by the program");

    /** What sells best is counted in [past] orders: nobody knows what tomorrow's customers will ask for. */
    fun store(assumptions: Assumptions, past: List<Basket>): Storage {
        val warehouse = Warehouse(assumptions)
        val station = warehouse.packingStation
        val numbered = Storage.asNumbered(assumptions)
        return when (this) {
            SCATTERED -> numbered
            NEAR_STATION -> bestSellersFirst(past, numbered.locations.sortedBy {
                val place = warehouse.pointOf(it)
                warehouse.distance(station, place) + warehouse.distance(place, station)
            })
            EVERY_AISLE -> bestSellersFirst(past, numbered.locations.sortedBy { it.position })
            IMPROVED -> StorageSearch(assumptions, past).apply { trySwaps(StorageSearch.ENOUGH_SWAPS) }.storage
        }
    }

    private fun bestSellersFirst(past: List<Basket>, bestLocationsFirst: List<Location>): Storage {
        val sales = past.flatMap { it.products }.groupingBy { it }.eachCount()
        val bestSellersFirst = bestLocationsFirst.indices.sortedByDescending { sales[it] ?: 0 }
        val locationOf = bestSellersFirst.zip(bestLocationsFirst).toMap()
        return Storage(bestLocationsFirst.indices.map { locationOf.getValue(it) })
    }
}

/** Twenty days of orders to learn from. Their seeds are far from those of the days used to compare. */
fun pastBaskets(assumptions: Assumptions): List<Basket> = (1..PAST_DAYS).flatMap { generateBaskets(assumptions, seed = 1000L + it) }

const val PAST_DAYS = 20
