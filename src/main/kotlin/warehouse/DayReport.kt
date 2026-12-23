package warehouse

import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** Turns what happened in one day into the figures we care about. */
class DayReport(private val assumptions: Assumptions, result: DayResult) {
    private val pickedOrders = result.pickedOrders

    init {
        require(pickedOrders.isNotEmpty()) { "There is nothing to report on a day without orders" }
    }

    val orders = pickedOrders.size
    val lines = pickedOrders.sumOf { it.order.lines.size }
    val metres = result.trips.sumOf { it.metres }
    val metresPerOrder = metres.toDouble() / orders
    val onTime = pickedOrders.count(::isOnTime)
    val onTimeShare = onTime.toDouble() / orders
    val averageWait = averageWait(pickedOrders)
    val longestWait = pickedOrders.maxOf { it.waited }
    val averageLeadTime = total(pickedOrders.map { it.leadTime }) / orders
    val lastOrderReadyAt = pickedOrders.maxOf { it.readyAt }

    /** Share of the pickers' presence spent on a trip. They are present until the last order is ready. */
    val busyShare: Double = run {
        val present = maxOf(lastOrderReadyAt, assumptions.ordersPerHour.size.hours) * assumptions.pickers
        total(result.trips.map { it.endedAt - it.startedAt }) / present
    }

    private fun isOnTime(picked: PickedOrder) = picked.leadTime <= assumptions.promisedWithin

    fun asText(): String = buildString {
        appendLine("Orders            $orders ($lines items)")
        appendLine("Ready on time     $onTime of $orders (${percent(onTimeShare)}), promised within ${assumptions.promisedWithin}")
        appendLine("Distance walked   ${decimal(metres / 1000.0)} km, ${decimal(metresPerOrder)} m per order")
        appendLine("Wait to be taken  ${minutes(averageWait)} on average, ${minutes(longestWait)} at worst")
        appendLine("Arrival to ready  ${minutes(averageLeadTime)} on average")
        appendLine("Pickers busy      ${percent(busyShare)} of the time")
        appendLine("Last order ready  ${clock(lastOrderReadyAt)}")
        appendLine()
        appendLine("Orders by hour of arrival")
        appendLine("  hour    orders   on time   average wait")
        pickedOrders.groupBy { it.order.arrivedAt.inWholeHours }.toSortedMap().forEach { (hour, picked) ->
            val share = percent(picked.count(::isOnTime).toDouble() / picked.size)
            appendLine("  ${clock(hour.hours)}   ${"%6d   %7s   %12s".fill(picked.size, share, minutes(averageWait(picked)))}")
        }
    }

    private fun clock(sinceOpening: Duration): String =
        (assumptions.openingHour.hours + sinceOpening).toComponents { hours, minutes, _, _ -> "%02d:%02d".fill(hours, minutes) }
}

private fun averageWait(picked: List<PickedOrder>): Duration = total(picked.map { it.waited }) / picked.size

private fun total(durations: List<Duration>): Duration = durations.fold(Duration.ZERO, Duration::plus)

internal fun decimal(value: Double) = "%.1f".fill(value)

internal fun percent(share: Double) = decimal(share * 100) + "%"

private fun minutes(duration: Duration) = duration.toComponents { minutes, seconds, _ -> "%d min %02d s".fill(minutes, seconds) }

// Locale.ROOT: the text must not change with the language of the computer.
internal fun String.fill(vararg values: Any) = format(Locale.ROOT, *values)
