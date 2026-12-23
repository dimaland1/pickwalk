package warehouse

import kotlin.time.Duration

/** What happened to one order. Times are counted from opening. */
data class PickedOrder(
    val order: Order,
    val picker: Int,
    val startedAt: Duration,
    val readyAt: Duration,
    val metres: Int,
) {
    val waited: Duration get() = startedAt - order.arrivedAt
    val leadTime: Duration get() = readyAt - order.arrivedAt
    val workTime: Duration get() = readyAt - startedAt
}

/**
 * One day in the warehouse, with the simplest way of working: a free picker takes the oldest
 * waiting order, fetches it, brings it back, and only then takes another one.
 *
 * Pickers stay until the last order is ready.
 */
class WarehouseDay(private val assumptions: Assumptions, private val orders: List<Order>) {

    private sealed interface Event {
        data class OrderArrived(val order: Order) : Event
        data class PickerReturned(val picked: PickedOrder) : Event
    }

    private val warehouse = Warehouse(assumptions)
    private val simulation = Simulation<Event>()

    private val waitingOrders = ArrayDeque<Order>()
    private val freePickers = ArrayDeque((1..assumptions.pickers).toList())
    private val pickedOrders = mutableListOf<PickedOrder>()

    /** Runs the whole day and returns the orders in the order they became ready. */
    fun run(): List<PickedOrder> {
        orders.forEach { simulation.schedule(it.arrivedAt, Event.OrderArrived(it)) }
        simulation.run(::handle)
        return pickedOrders
    }

    private fun handle(event: Event) {
        when (event) {
            is Event.OrderArrived -> waitingOrders.addLast(event.order)
            is Event.PickerReturned -> {
                pickedOrders += event.picked
                freePickers.addLast(event.picked.picker)
            }
        }
        startNextOrder()
    }

    /** One event frees one picker or adds one order, so at most one trip can start. */
    private fun startNextOrder() {
        if (waitingOrders.isEmpty() || freePickers.isEmpty()) return
        val order = waitingOrders.removeFirst()
        val picker = freePickers.removeFirst()

        val metres = warehouse.tripDistance(order.lines)
        val readyAt = simulation.now + workTime(order, metres)
        val picked = PickedOrder(order, picker, startedAt = simulation.now, readyAt = readyAt, metres = metres)
        simulation.schedule(readyAt, Event.PickerReturned(picked))
    }

    private fun workTime(order: Order, metres: Int): Duration =
        assumptions.timePerOrder + assumptions.timePerPick * order.lines.size + assumptions.timePerMetre * metres
}
