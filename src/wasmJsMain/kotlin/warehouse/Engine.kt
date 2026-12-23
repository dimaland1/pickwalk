@file:OptIn(ExperimentalJsExport::class)

package warehouse

import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

// The door between the page and the simulator.

/**
 * Settings go in, a whole day comes out. [maxPickersPerAisle] is 0 when there is no limit.
 * [orderPercent] is 100 for the usual number of orders. [storage] is the name of a [StorageRule],
 * or empty when every product sells equally well.
 */
@JsExport
fun playDay(
    seed: Int,
    pickers: Int,
    ordersPerBatch: Int,
    orderPercent: Int,
    canPass: Boolean,
    oneWay: Boolean,
    maxPickersPerAisle: Int,
    storage: String,
): String {
    val usual = Assumptions()
    val assumptions = usual.copy(
        pickers = pickers,
        ordersPerBatch = ordersPerBatch,
        ordersPerHour = usual.ordersPerHour.map { it * orderPercent / 100 },
        demand = if (storage.isEmpty()) Demand.EQUAL else Demand.FAVOURITES,
        aisleRules = AisleRules(canPass, oneWay, maxPickersPerAisle.takeIf { it > 0 }),
    )
    return if (storage.isEmpty()) dayAsJson(assumptions, seed.toLong())
    else dayAsJson(assumptions, seed.toLong(), storedAs(StorageRule.valueOf(storage), oneWay))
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

private fun storedAs(rule: StorageRule, oneWay: Boolean): Storage = storages.getOrPut(rule to oneWay) {
    if (rule == StorageRule.IMPROVED) {
        val search = searches.getOrPut(oneWay) { SearchProgress(oneWay) }
        while (!search.done) search.goOn()
        search.storage
    } else {
        rule.store(favourites(oneWay), pastBaskets(favourites(oneWay)))
    }
}
