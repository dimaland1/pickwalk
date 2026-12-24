package warehouse

import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** One day played with one method. */
class PlayedDay(val seed: Long, val method: Method, val result: DayResult)

/**
 * Everything that happened, as CSV files to open in a spreadsheet or to analyse. Each file starts
 * with the names of its columns. Clock times are hh:mm:ss, durations are in seconds.
 */
class Journal(private val assumptions: Assumptions, private val days: List<PlayedDay>) {
    /** The content of each file, by name. */
    fun files(): Map<String, String> = mapOf(
        "orders.csv" to orders(),
        "trips.csv" to trips(),
        "hours.csv" to hours(),
        "decisions.csv" to decisions(),
    )

    /** One row for each order. */
    private fun orders() = table("day,method,order,arrived,left,ready,items,aisles,wait_s,total_s,on_time") { day ->
        day.result.pickedOrders.sortedBy { it.order.id }.map { picked ->
            val places = picked.order.lines
            listOf(
                picked.order.id, clock(picked.order.arrivedAt), clock(picked.startedAt), clock(picked.readyAt),
                places.size, places.map { it.aisle }.distinct().size,
                seconds(picked.waited), seconds(picked.leadTime), yesNo(picked.leadTime <= assumptions.promisedWithin),
            )
        }
    }

    /** One row for each trip. held_up_s is the time lost behind other pickers. */
    private fun trips() = table("day,method,trip,picker,left,delivered,back,orders,order_numbers,items,metres,lasted_s,held_up_s") { day ->
        day.result.trips.sortedBy { it.startedAt }.mapIndexed { index, trip ->
            val lasted = trip.endedAt - trip.startedAt
            val work = assumptions.timePerMetre * trip.metres + assumptions.timePerPick * trip.picks.size + assumptions.timePerOrder * trip.orders.size
            listOf(
                index + 1, trip.picker, clock(trip.startedAt), clock(trip.deliveredAt), clock(trip.endedAt),
                trip.orders.size, numbers(trip.orders), trip.picks.size, trip.metres, seconds(lasted), seconds(lasted - work),
            )
        }
    }

    /** One row for each hour in which orders arrived. */
    private fun hours() = table("day,method,hour,orders,on_time,average_wait_s,longest_wait_s,trips_started,metres") { day ->
        val trips = day.result.trips.groupBy { it.startedAt.inWholeHours }
        day.result.pickedOrders.groupBy { it.order.arrivedAt.inWholeHours }.toList().sortedBy { it.first }.map { (hour, picked) ->
            val started = trips[hour].orEmpty()
            listOf(
                clock(hour.hours), picked.size, picked.count { it.leadTime <= assumptions.promisedWithin },
                seconds(picked.fold(Duration.ZERO) { sum, it -> sum + it.waited } / picked.size), seconds(picked.maxOf { it.waited }),
                started.size, started.sumOf { it.metres },
            )
        }
    }

    /** One row for each trip that was compared, the chosen one included. Zones have no such choice to make. */
    private fun decisions() = table("day,method,decision,time,picker,waiting,oldest_wait_s,taken,order_numbers,expected_s,score") { day ->
        day.result.decisions.flatMapIndexed { index, decision ->
            val choice = decision.choice
            val start = listOf(index + 1, clock(decision.time), decision.picker, decision.waiting, seconds(decision.oldestWait))
            if (choice.considered.isEmpty()) listOf(start + listOf(yesNo(true), numbers(choice.orders), "", ""))
            else choice.considered.map { option ->
                start + listOf(yesNo(option.orders === choice.orders), numbers(option.orders), seconds(option.lasts), rounded(option.score))
            }
        }
    }

    private fun table(columns: String, rows: (PlayedDay) -> List<List<Any>>): String = buildString {
        appendLine(columns)
        for (day in days) for (row in rows(day)) appendLine((listOf<Any>(day.seed, day.method.name.lowercase()) + row).joinToString(","))
    }

    private fun numbers(orders: List<Order>) = orders.joinToString(" ") { it.id.toString() }

    private fun yesNo(value: Boolean) = if (value) "yes" else "no"

    private fun seconds(duration: Duration) = duration.inWholeSeconds

    private fun rounded(value: Double) = (value * 100).roundToLong() / 100.0

    private fun clock(sinceOpening: Duration) = (assumptions.openingHour.hours + sinceOpening).toComponents { hours, minutes, seconds, _ ->
        listOf(hours, minutes, seconds).joinToString(":") { it.toString().padStart(2, '0') }
    }
}
