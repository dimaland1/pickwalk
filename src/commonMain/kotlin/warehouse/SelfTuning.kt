package warehouse

/**
 * Lets the [Dispatcher] adjust its own settings, one evening after the other.
 *
 * Each evening it plays the last days again with one setting a little higher, then a little lower,
 * and keeps the change if more orders would have been on time. It only ever looks at days that are over.
 */
class SelfTuning(private val assumptions: Assumptions, private val method: Method, start: DispatcherSettings = assumptions.dispatcher) {
    var settings = start
        private set

    private val pastDays = ArrayDeque<List<Order>>()
    private var evening = 0

    fun learnFrom(day: List<Order>) {
        pastDays.addLast(day)
        if (pastDays.size > DAYS_REMEMBERED) pastDays.removeFirst()

        val change = CHANGES[evening++ % CHANGES.size]
        settings = listOf(settings, change(settings, 1), change(settings, -1)).distinct().maxBy(::ordersOnTime)
    }

    /** An order left waiting beyond the limit costs far more than a late one. */
    private fun ordersOnTime(settings: DispatcherSettings): Int {
        val tried = assumptions.copy(batching = Batching.DISPATCHER, dispatcher = settings)
        return pastDays.sumOf { day ->
            method.simulate(tried, day).pickedOrders.sumOf { picked ->
                (if (picked.leadTime <= assumptions.promisedWithin) 1 else 0) - (if (picked.waited > assumptions.longestWait) 20 else 0)
            }
        }
    }

    private companion object {
        const val DAYS_REMEMBERED = 5

        /** One change for each setting: the sign says up or down. */
        val CHANGES: List<(DispatcherSettings, Int) -> DispatcherSettings> = listOf(
            { it, sign -> it.copy(perItem = maxOf(0.0, it.perItem + sign * 0.05)) },
            { it, sign -> it.copy(urgency = maxOf(0.0, it.urgency + sign * 0.25)) },
        )
    }
}
