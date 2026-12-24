package warehouse

import kotlin.time.DurationUnit

/** Plays the same busy days with each way of taking orders, up to four per trip, by the shortest route. */
class DispatcherComparison(assumptions: Assumptions, private val seeds: LongRange) {
    private val assumptions = assumptions.copy(route = RouteRule.SHORTEST)

    /** Settings nobody would choose: every order that can be on time is worth the same. */
    private val careless = DispatcherSettings(urgency = 0.0, perItem = 0.0)

    fun asText(): String {
        val dispatcher = assumptions.copy(batching = Batching.DISPATCHER)
        val rows = listOf<Pair<String, () -> List<DayReport>>>(
            "oldest orders" to { sameEveryDay(assumptions.copy(batching = Batching.OLDEST)) },
            "nearby orders" to { sameEveryDay(assumptions.copy(batching = Batching.NEARBY)) },
            "dispatcher" to { sameEveryDay(dispatcher) },
            "  tuning itself" to { tuningItself(dispatcher) },
            "  careless settings" to { sameEveryDay(dispatcher.copy(dispatcher = careless)) },
            "  careless, tuning itself" to { tuningItself(dispatcher.copy(dispatcher = careless)) },
        )
        // The rows do not depend on each other, so they are computed at the same time.
        val lines = rows.parallelStream().map { (name, days) -> row(name, figures(days())) }.toList()
        return (listOf(row("Orders chosen by", listOf("on time", "last 10 days", "worst day", "average", "longest wait", "metres"))) + lines)
            .joinToString("\n", postfix = "\n")
    }

    private fun sameEveryDay(setting: Assumptions) = seeds.map { play(setting, generateOrders(setting, it)) }

    /** Each evening changes the settings of the next day. */
    private fun tuningItself(setting: Assumptions): List<DayReport> {
        val tuning = SelfTuning(setting, Method.BATCHES)
        return seeds.map { seed ->
            val orders = generateOrders(setting, seed)
            play(setting.copy(dispatcher = tuning.settings), orders).also { tuning.learnFrom(orders) }
        }
    }

    private fun play(setting: Assumptions, orders: List<Order>) = DayReport(setting, Method.BATCHES.simulate(setting, orders))

    private fun figures(days: List<DayReport>) = listOf(
        percent(days.map { it.onTimeShare }.average()),
        percent(days.takeLast(10).map { it.onTimeShare }.average()),
        percent(days.minOf { it.onTimeShare }),
        "%.1f min".fill(days.map { it.averageLeadTime.toDouble(DurationUnit.MINUTES) }.average()),
        "%.1f min".fill(days.maxOf { it.longestWait.toDouble(DurationUnit.MINUTES) }),
        "%.1f m".fill(days.map { it.metresPerOrder }.average()),
    )

    private fun row(name: String, cells: List<String>) = "%-27s".fill(name) + cells.joinToString("") { "%14s".fill(it) }
}
