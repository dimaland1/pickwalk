package warehouse

import kotlin.time.Duration

/**
 * One trip by one picker, from leaving to being free again. The boxes are delivered at
 * [deliveredAt]; the picker may still have to walk back after that.
 */
data class Trip(
    val picker: Int,
    val orders: List<Order>,
    val deliveredAt: Duration,
    val metres: Int,
    val path: List<Moment>,
    val picks: List<Pick>,
) {
    val startedAt: Duration get() = path.first().time
    val endedAt: Duration get() = path.last().time

    constructor(picker: Int, orders: List<Order>, walk: Walk) :
        this(picker, orders, walk.deliveredAt!!, walk.metres, walk.path, walk.picks)
}

/** An order that had to wait at some place until a picker took it. */
data class Wait(val order: Order, val place: Point, val from: Duration, val until: Duration)

/** What happened to one order. [startedAt] is when a picker first took it. */
data class PickedOrder(val order: Order, val startedAt: Duration, val readyAt: Duration) {
    val waited: Duration get() = startedAt - order.arrivedAt
    val leadTime: Duration get() = readyAt - order.arrivedAt
}

/** Why a picker left with these orders. [waiting] counts the orders there were to choose from. */
data class Decision(val time: Duration, val picker: Int, val waiting: Int, val oldestWait: Duration, val choice: Choice)

/** Everything that happened in one day. */
data class DayResult(
    val trips: List<Trip>,
    val waits: List<Wait>,
    val pickedOrders: List<PickedOrder>,
    val decisions: List<Decision> = emptyList(),
)

/**
 * One day in which any picker can go anywhere. A free picker takes up to [ordersPerTrip] waiting
 * orders, chosen by [Batching], fetches them all in one trip and brings them back together.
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

    private val warehouse = Warehouse(assumptions)
    private val router = Router(assumptions, warehouse)
    private val simulation = Simulation()
    private val traffic = Traffic(warehouse, assumptions, simulation)

    private val waitingOrders = ArrayDeque<Order>()
    private val freePickers = ArrayDeque((1..assumptions.pickers).toList())
    private val trips = mutableListOf<Trip>()
    private val chooser = assumptions.batching.chooser(assumptions, router)
    private val decisions = mutableListOf<Decision>()

    fun run(): DayResult {
        orders.forEach { simulation.schedule(it.arrivedAt) { orderArrives(it) } }
        simulation.run()

        val pickedOrders = trips.flatMap { trip -> trip.orders.map { PickedOrder(it, trip.startedAt, trip.deliveredAt) } }
        val waits = pickedOrders.filter { it.waited > Duration.ZERO }
            .map { Wait(it.order, warehouse.packingStation, from = it.order.arrivedAt, until = it.startedAt) }
        return DayResult(trips, waits, pickedOrders, decisions)
    }

    private fun orderArrives(order: Order) {
        waitingOrders.addLast(order)
        startNextTrip()
    }

    private fun pickerReturns(trip: Trip) {
        trips += trip
        freePickers.addLast(trip.picker)
        startNextTrip()
    }

    /** One event frees one picker or adds one order, so at most one trip can start. */
    private fun startNextTrip() {
        if (waitingOrders.isEmpty() || freePickers.isEmpty()) return
        val picker = freePickers.removeFirst()
        val choice = chooser.choose(Situation(simulation.now, picker, waitingOrders, ordersPerTrip))
        val oldestWait = simulation.now - waitingOrders.first().arrivedAt
        decisions += Decision(simulation.now, picker, waitingOrders.size, oldestWait, choice)
        val taken = choice.orders
        waitingOrders -= taken.toSet()

        val plan = Plan(warehouse, start = warehouse.packingStation)
        plan.takeBoxes(taken.size)
        router.route(taken.flatMap { it.items() }).forEach(plan::fetch)
        plan.goTo(warehouse.packingStation)
        plan.handOver(taken.size)

        traffic.send(plan) { walk -> pickerReturns(Trip(picker, taken, walk)) }
    }
}
