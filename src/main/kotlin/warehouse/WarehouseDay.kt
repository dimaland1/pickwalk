package warehouse

import kotlin.time.Duration

/** One walk through the warehouse by one picker. Times are counted from opening. */
data class Trip(
    val picker: Int,
    val orders: List<Order>,
    val startedAt: Duration,
    val endedAt: Duration,
    val metres: Int,
)

/** What happened to one order. [startedAt] is when a picker first took it. */
data class PickedOrder(val order: Order, val startedAt: Duration, val readyAt: Duration) {
    val waited: Duration get() = startedAt - order.arrivedAt
    val leadTime: Duration get() = readyAt - order.arrivedAt
}

/** Everything that happened in one day. */
data class DayResult(val trips: List<Trip>, val pickedOrders: List<PickedOrder>)

/**
 * One day in which any picker can go anywhere. A free picker takes the oldest waiting orders, up
 * to [ordersPerTrip], fetches them all in one trip and brings them back together.
 *
 * Nobody waits for a trip to fill up: when a single order is waiting, the picker leaves with it.
 * Pickers stay until the last order is ready.
 */
class WarehouseDay(
    private val assumptions: Assumptions,
    private val orders: List<Order>,
    private val ordersPerTrip: Int,
) {
    init {
        require(ordersPerTrip > 0) { "A picker must take at least one order" }
    }

    private sealed interface Event {
        data class OrderArrived(val order: Order) : Event
        data class PickerReturned(val trip: Trip) : Event
    }

    private val warehouse = Warehouse(assumptions)
    private val simulation = Simulation<Event>()

    private val waitingOrders = ArrayDeque<Order>()
    private val freePickers = ArrayDeque((1..assumptions.pickers).toList())
    private val trips = mutableListOf<Trip>()

    fun run(): DayResult {
        orders.forEach { simulation.schedule(it.arrivedAt, Event.OrderArrived(it)) }
        simulation.run(::handle)
        return DayResult(
            trips = trips,
            pickedOrders = trips.flatMap { trip -> trip.orders.map { PickedOrder(it, trip.startedAt, trip.endedAt) } },
        )
    }

    private fun handle(event: Event) {
        when (event) {
            is Event.OrderArrived -> waitingOrders.addLast(event.order)
            is Event.PickerReturned -> {
                trips += event.trip
                freePickers.addLast(event.trip.picker)
            }
        }
        startNextTrip()
    }

    /** One event frees one picker or adds one order, so at most one trip can start. */
    private fun startNextTrip() {
        if (waitingOrders.isEmpty() || freePickers.isEmpty()) return
        val picker = freePickers.removeFirst()
        val taken = List(minOf(ordersPerTrip, waitingOrders.size)) { waitingOrders.removeFirst() }
        val locations = taken.flatMap { it.lines }

        val metres = warehouse.tripDistance(locations)
        val endedAt = simulation.now + assumptions.workTime(orders = taken.size, items = locations.size, metres = metres)
        simulation.schedule(endedAt, Event.PickerReturned(Trip(picker, taken, simulation.now, endedAt, metres)))
    }
}
