package warehouse

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** Turns what happened in one day into the figures we care about. */
class DayReport(val assumptions: Assumptions, result: DayResult) {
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

    /** The same figures for the orders of each hour of arrival. */
    val byHour: List<Pair<Int, HourReport>>
        get() = pickedOrders.groupBy { it.order.arrivedAt.inWholeHours.toInt() }.toList().sortedBy { (hour, _) -> hour }
            .map { (hour, picked) ->
                hour to HourReport(picked.size, picked.count(::isOnTime).toDouble() / picked.size, averageWait(picked))
            }

    private fun isOnTime(picked: PickedOrder) = picked.leadTime <= assumptions.promisedWithin
}

data class HourReport(val orders: Int, val onTimeShare: Double, val averageWait: Duration)

private fun averageWait(picked: List<PickedOrder>): Duration = total(picked.map { it.waited }) / picked.size

private fun total(durations: List<Duration>): Duration = durations.fold(Duration.ZERO, Duration::plus)
