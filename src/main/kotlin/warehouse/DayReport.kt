package warehouse

import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** Turns the picked orders of one day into the figures we care about. */
class DayReport(private val assumptions: Assumptions, private val pickedOrders: List<PickedOrder>) {
    init {
        require(pickedOrders.isNotEmpty()) { "There is nothing to report on a day without orders" }
    }

    val orders = pickedOrders.size
    val lines = pickedOrders.sumOf { it.order.lines.size }
    val metres = pickedOrders.sumOf { it.metres }
    val onTime = pickedOrders.count(::isOnTime)
    val averageWait = averageWait(pickedOrders)
    val longestWait = pickedOrders.maxOf { it.waited }
    val lastOrderReadyAt = pickedOrders.maxOf { it.readyAt }

    /** Share of the pickers' presence spent on an order. They are present until the last order is ready. */
    val busyShare: Double = run {
        val present = maxOf(lastOrderReadyAt, assumptions.ordersPerHour.size.hours) * assumptions.pickers
        total(pickedOrders.map { it.workTime }) / present
    }

    private fun isOnTime(picked: PickedOrder) = picked.leadTime <= assumptions.promisedWithin

    fun asText(): String = buildString {
        appendLine("Orders            $orders ($lines items)")
        appendLine("Ready on time     $onTime of $orders (${percent(onTime.toDouble() / orders)}), promised within ${assumptions.promisedWithin}")
        appendLine("Distance walked   ${decimal(metres / 1000.0)} km, ${metres / orders} m per order")
        appendLine("Wait for a picker ${minutes(averageWait)} on average, ${minutes(longestWait)} at worst")
        appendLine("Pickers busy      ${percent(busyShare)} of the time")
        appendLine("Last order ready  ${clock(lastOrderReadyAt)}")
        appendLine()
        appendLine("Orders by hour of arrival")
        appendLine("  hour    orders   on time   average wait")
        pickedOrders.groupBy { it.order.arrivedAt.inWholeHours }.toSortedMap().forEach { (hour, picked) ->
            val onTimeShare = percent(picked.count(::isOnTime).toDouble() / picked.size)
            appendLine("  ${clock(hour.hours)}   ${"%6d   %7s   %12s".fill(picked.size, onTimeShare, minutes(averageWait(picked)))}")
        }
    }

    private fun clock(sinceOpening: Duration): String =
        (assumptions.openingHour.hours + sinceOpening).toComponents { hours, minutes, _, _ -> "%02d:%02d".fill(hours, minutes) }
}

private fun averageWait(picked: List<PickedOrder>): Duration = total(picked.map { it.waited }) / picked.size

private fun total(durations: List<Duration>): Duration = durations.fold(Duration.ZERO, Duration::plus)

private fun decimal(value: Double) = "%.1f".fill(value)

private fun percent(share: Double) = decimal(share * 100) + "%"

private fun minutes(duration: Duration) = duration.toComponents { minutes, seconds, _ -> "%d min %02d s".fill(minutes, seconds) }

// Locale.ROOT: the text must not change with the language of the computer.
private fun String.fill(vararg values: Any) = format(Locale.ROOT, *values)
