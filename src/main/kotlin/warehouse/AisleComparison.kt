package warehouse

import kotlin.time.DurationUnit

/** Plays the same days with every method, under every rule of the aisles. */
class AisleComparison(private val assumptions: Assumptions, private val seeds: Iterable<Long>) {
    private class Average(days: List<DayReport>) {
        val onTime = days.map { it.onTimeShare }.average()
        val leadTime = days.map { it.averageLeadTime.toDouble(DurationUnit.MINUTES) }.average()
    }

    private val results: Map<AisleRules, List<Average>> = AisleRules.ALL.associateWith { rules ->
        val setting = assumptions.copy(aisleRules = rules)
        Method.entries.map { method ->
            Average(seeds.map { seed -> DayReport(setting, method.simulate(setting, generateOrders(setting, seed))) })
        }
    }

    fun asText(): String = buildString {
        appendLine("Orders ready on time, and minutes from arrival to ready")
        appendLine()
        appendLine(row("Aisles", "Direction", "At once", Method.entries.map { it.label(assumptions) }))
        results.forEach { (rules, averages) ->
            appendLine(
                row(
                    if (rules.maxPickers == 1) "any" else if (rules.canPass) "wide" else "narrow",
                    if (rules.oneWay) "one way" else "free",
                    rules.maxPickers?.toString() ?: "no limit",
                    averages.map { "${percent(it.onTime)}  ${"%5.1f".fill(it.leadTime)} min" },
                ),
            )
        }
    }

    private fun row(width: String, direction: String, limit: String, methods: List<String>) =
        "%-7s %-10s %-9s".fill(width, direction, limit) + methods.joinToString("") { "%23s".fill(it) }
}
