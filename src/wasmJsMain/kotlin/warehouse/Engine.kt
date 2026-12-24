@file:OptIn(ExperimentalJsExport::class)

package warehouse

import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

// The door between the page and the simulator.

/**
 * Settings go in, a whole day comes out. [maxPickersPerAisle] is 0 when there is no limit.
 * [orderPercent] is 100 for the usual number of orders. [storage] is the name of a [StorageRule],
 * or empty when every product sells equally well. [batching] is the name of a [Batching].
 */
@JsExport
fun playDay(
    seed: Int, pickers: Int, pickersPerZone: Int, ordersPerBatch: Int, orderPercent: Int, canPass: Boolean, oneWay: Boolean,
    maxPickersPerAisle: Int, storage: String, shortestRoute: Boolean, batching: String,
): String {
    val assumptions = chosen(pickers, pickersPerZone, ordersPerBatch, orderPercent, canPass, oneWay, maxPickersPerAisle, storage, shortestRoute, batching)
    return dayAsJson(assumptions, seed.toLong(), storedAs(storage, assumptions))
}

/** The [Journal] of several days in a row, from day [seed] on, as a JSON object: the name and the text of each file. */
@JsExport
fun writeJournal(
    days: Int, seed: Int, pickers: Int, pickersPerZone: Int, ordersPerBatch: Int, orderPercent: Int, canPass: Boolean, oneWay: Boolean,
    maxPickersPerAisle: Int, storage: String, shortestRoute: Boolean, batching: String,
): String {
    val assumptions = chosen(pickers, pickersPerZone, ordersPerBatch, orderPercent, canPass, oneWay, maxPickersPerAisle, storage, shortestRoute, batching)
    val stored = storedAs(storage, assumptions)
    val played = (seed..<seed + days).flatMap { day ->
        val orders = generateOrders(assumptions, day.toLong(), stored)
        Method.entries.map { PlayedDay(day.toLong(), it, it.simulate(assumptions, orders)) }
    }
    return filesAsJson(Journal(assumptions, played).files())
}

private fun chosen(
    pickers: Int, pickersPerZone: Int, ordersPerBatch: Int, orderPercent: Int, canPass: Boolean, oneWay: Boolean,
    maxPickersPerAisle: Int, storage: String, shortestRoute: Boolean, batching: String,
): Assumptions {
    val usual = Assumptions()
    return usual.withOrders(orderPercent).copy(
        pickers = pickers,
        pickersPerZone = pickersPerZone,
        ordersPerBatch = ordersPerBatch,
        route = if (shortestRoute) RouteRule.SHORTEST else RouteRule.S_SHAPE,
        batching = Batching.valueOf(batching),
        demand = if (storage.isEmpty()) Demand.EQUAL else Demand.FAVOURITES,
        aisleRules = AisleRules(canPass, oneWay, maxPickersPerAisle.takeIf { it > 0 }),
    )
}

/**
 * Goes on with the search for a better storage, for a short while, and tells how far it is. The
 * page calls this until [SearchProgress.done], to show the products moving.
 */
@JsExport
fun searchStorage(oneWay: Boolean): String {
    val progress = searches.getOrPut(oneWay) { SearchProgress(oneWay) }
    progress.goOn()
    return progress.asJson()
}

private class SearchProgress(oneWay: Boolean) {
    private val assumptions = favourites(oneWay)
    private val past = pastBaskets(assumptions)
    private val search = StorageSearch(assumptions, past)
    private var tried = 0

    val done get() = tried == StorageSearch.ENOUGH_SWAPS
    val storage get() = search.storage

    /** Most of the gain comes from the first swaps, so the first steps are the shortest. */
    fun goOn() {
        val swaps = (tried / 8).coerceIn(50, 2_000).coerceAtMost(StorageSearch.ENOUGH_SWAPS - tried)
        search.trySwaps(swaps)
        tried += swaps
    }

    fun asJson() = searchAsJson(done, search.metres.toDouble() / past.size, past, storage, days = PAST_DAYS)
}

private val searches = mutableMapOf<Boolean, SearchProgress>()
private val storages = mutableMapOf<Pair<StorageRule, Boolean>, Storage>()

/** Pickers and aisle widths do not change which storage is chosen. Only the direction of the aisles does. */
private fun favourites(oneWay: Boolean) = Assumptions(demand = Demand.FAVOURITES, aisleRules = AisleRules(oneWay = oneWay))

private fun storedAs(name: String, assumptions: Assumptions): Storage =
    if (name.isEmpty()) Storage.asNumbered(assumptions) else storedAs(StorageRule.valueOf(name), assumptions.aisleRules.oneWay)

private fun storedAs(rule: StorageRule, oneWay: Boolean): Storage = storages.getOrPut(rule to oneWay) {
    if (rule == StorageRule.IMPROVED) {
        val search = searches.getOrPut(oneWay) { SearchProgress(oneWay) }
        while (!search.done) search.goOn()
        search.storage
    } else {
        rule.store(favourites(oneWay), pastBaskets(favourites(oneWay)))
    }
}
