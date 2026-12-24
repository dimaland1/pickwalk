package warehouse

import kotlin.time.DurationUnit

/** Plays the same days with every method, for each way of choosing the route and the orders of a trip. */
class ChoiceComparison(private val assumptions: Assumptions, private val seeds: Iterable<Long>) {
    private val choices = listOf(Batching.OLDEST, Batching.NEARBY).flatMap { batching ->
        RouteRule.entries.map { route -> assumptions.copy(batching = batching, route = route) }
    }

    fun asText(): String = buildString {
        appendLine(row("Orders taken", "Route", Method.entries.map { it.label(assumptions) }))
        for (choice in choices) {
            appendLine(row(choice.batching.name.lowercase(), if (choice.route == RouteRule.SHORTEST) "shortest" else "S-shape", Method.entries.map { method ->
                val days = seeds.map { DayReport(choice, method.simulate(choice, generateOrders(choice, it))) }
                val leadTime = days.map { it.averageLeadTime.toDouble(DurationUnit.MINUTES) }.average()
                "%6s %5.1f m %5.1f min".fill(percent(days.map { it.onTimeShare }.average()), days.map { it.metresPerOrder }.average(), leadTime)
            }))
        }
    }

    private fun row(orders: String, route: String, methods: List<String>) =
        "%-13s %-9s".fill(orders, route) + methods.joinToString("") { "%27s".fill(it) }
}
