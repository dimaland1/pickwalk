package warehouse

import kotlin.time.DurationUnit

/**
 * Plays the same days with every method. Each seed is one day, and on that day all methods
 * receive exactly the same orders, so a difference can only come from the method.
 */
class Comparison(private val assumptions: Assumptions, seeds: Iterable<Long>) {
    private val days: List<Map<Method, DayReport>> = seeds.map { seed ->
        val orders = generateOrders(assumptions, seed)
        Method.entries.associateWith { DayReport(assumptions, it.simulate(assumptions, orders)) }
    }

    /** One figure of one method, day after day. */
    fun figures(method: Method, figure: (DayReport) -> Double): List<Double> = days.map { figure(it.getValue(method)) }

    /** How far a method is from the simplest one, day by day. */
    fun differences(method: Method, figure: (DayReport) -> Double): List<Double> =
        figures(method, figure).zip(figures(Method.ONE_AT_A_TIME, figure)) { value, reference -> value - reference }

    fun asText(): String = buildString {
        appendLine("Average day             ready on time   walked per order   arrival to ready   pickers busy")
        Method.entries.forEach { method ->
            val onTime = percent(figures(method) { it.onTimeShare }.average())
            val metres = decimal(figures(method) { it.metresPerOrder }.average()) + " m"
            val leadTime = decimal(figures(method) { it.averageLeadTime.toDouble(DurationUnit.MINUTES) }.average()) + " min"
            val busy = percent(figures(method) { it.busyShare }.average())
            appendLine("%-23s %13s   %16s   %16s   %12s".fill(method.label(assumptions), onTime, metres, leadTime, busy))
        }
        Method.entries.filter { it != Method.ONE_AT_A_TIME }.forEach { method ->
            appendLine()
            appendLine("${method.label(assumptions)}, against one order at a time on the same day")
            val onTime = differences(method) { it.onTimeShare * 100 }
            val metres = differences(method) { it.metresPerOrder }
            appendLine("  ready on time     ${spread(onTime, "points")}, better on ${onTime.count { it > 0 }} days of ${days.size}")
            appendLine("  walked per order  ${spread(metres, "m")}, shorter on ${metres.count { it < 0 }} days of ${days.size}")
        }
    }

    private fun spread(values: List<Double>, unit: String) =
        "%+.1f %s on average (from %+.1f to %+.1f)".fill(values.average(), unit, values.min(), values.max())
}
