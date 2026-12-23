package warehouse

import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** The figures of one day, ready to print. */
fun DayReport.asText(): String = buildString {
    appendLine("Orders            $orders ($lines items)")
    appendLine("Ready on time     $onTime of $orders (${percent(onTimeShare)}), promised within ${assumptions.promisedWithin}")
    appendLine("Distance walked   ${decimal(metres / 1000.0)} km, ${decimal(metresPerOrder)} m per order")
    appendLine("Wait to be taken  ${minutes(averageWait)} on average, ${minutes(longestWait)} at worst")
    appendLine("Arrival to ready  ${minutes(averageLeadTime)} on average")
    appendLine("Pickers busy      ${percent(busyShare)} of the time")
    appendLine("Last order ready  ${clock(lastOrderReadyAt, assumptions.openingHour)}")
    appendLine()
    appendLine("Orders by hour of arrival")
    appendLine("  hour    orders   on time   average wait")
    byHour.forEach { (hour, report) ->
        val time = clock(hour.hours, assumptions.openingHour)
        appendLine("  $time   ${"%6d   %7s   %12s".fill(report.orders, percent(report.onTimeShare), minutes(report.averageWait))}")
    }
}

private fun clock(sinceOpening: Duration, openingHour: Int): String =
    (openingHour.hours + sinceOpening).toComponents { hours, minutes, _, _ -> "%02d:%02d".fill(hours, minutes) }

private fun minutes(duration: Duration) = duration.toComponents { minutes, seconds, _ -> "%d min %02d s".fill(minutes, seconds) }

internal fun decimal(value: Double) = "%.1f".fill(value)

internal fun percent(share: Double) = decimal(share * 100) + "%"

// Locale.ROOT: the text must not change with the language of the computer.
internal fun String.fill(vararg values: Any) = format(Locale.ROOT, *values)
