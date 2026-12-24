package warehouse

import kotlin.time.DurationUnit

/** Plays the same days with pickers alone in their zone, in pairs, and without zones. */
class ZoneComparison(private val assumptions: Assumptions, private val seeds: Iterable<Long>) {
    private val organisations = listOf(1, 2).map { Method.ZONES to it } + listOf(Method.ONE_AT_A_TIME to 1, Method.BATCHES to 1)

    fun asText(): String = buildString {
        appendLine("%-24s %14s %18s %18s %18s".fill("${assumptions.pickers} pickers", "ready on time", "walked per order", "arrival to ready", "trips per order"))
        for ((method, pickersPerZone) in organisations) {
            val setting = assumptions.copy(pickersPerZone = pickersPerZone)
            val days = seeds.map { method.simulate(setting, generateOrders(setting, it)) }
            val reports = days.map { DayReport(setting, it) }
            appendLine(
                "%-24s %14s %16.1f m %14.1f min %18.2f".fill(
                    method.label(setting),
                    percent(reports.map { it.onTimeShare }.average()),
                    reports.map { it.metresPerOrder }.average(),
                    reports.map { it.averageLeadTime.toDouble(DurationUnit.MINUTES) }.average(),
                    days.map { it.trips.size.toDouble() / it.pickedOrders.size }.average(),
                ),
            )
        }
    }
}
