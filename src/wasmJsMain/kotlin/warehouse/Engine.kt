@file:OptIn(ExperimentalJsExport::class)

package warehouse

import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

/**
 * The only door between the page and the simulator: settings go in, a whole day comes out.
 * [maxPickersPerAisle] is 0 when there is no limit. [orderPercent] is 100 for the usual number of orders.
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
): String {
    val usual = Assumptions()
    val assumptions = usual.copy(
        pickers = pickers,
        ordersPerBatch = ordersPerBatch,
        ordersPerHour = usual.ordersPerHour.map { it * orderPercent / 100 },
        aisleRules = AisleRules(canPass, oneWay, maxPickersPerAisle.takeIf { it > 0 }),
    )
    return dayAsJson(assumptions, seed.toLong())
}
