package warehouse

import kotlin.time.Duration

/**
 * One day in which each picker keeps to their own zone, a few neighbouring aisles.
 *
 * An order starts in the farthest zone it needs. The picker there takes a box, fetches the items
 * of that zone, carries the box to the next zone the order needs, and walks back. The last picker
 * carries it to the packing station. There is no conveyor: boxes only move when someone carries them.
 *
 * Pickers handle one box at a time, in the order the boxes reached their zone.
 */
class ZonedDay(private val assumptions: Assumptions, private val orders: List<Order>) {
    init {
        require(assumptions.pickers <= assumptions.aisles) { "Every picker needs at least one aisle" }
    }

    /** An order on its way. [toPick] holds the items still missing. */
    private data class Box(val order: Order, val toPick: List<Location>, val firstTakenAt: Duration? = null)

    private class Zone(val picker: Int, val handover: Point) {
        val waitingBoxes = ArrayDeque<Box>()
        var pickerIsFree = true
    }

    private sealed interface Event {
        data class OrderArrived(val order: Order) : Event
        data class BoxDelivered(val box: Box) : Event
        data class PickerReturned(val trip: Trip) : Event
    }

    private val warehouse = Warehouse(assumptions)
    private val simulation = Simulation<Event>()

    // Zone 1 is nearest the packing station. Boxes are left in front of the last aisle of a zone,
    // the first one reached when coming from farther away.
    private val zones = (1..assumptions.aisles).groupBy(::zoneNumber).map { (number, aisles) ->
        Zone(picker = number, handover = warehouse.frontOf(aisles.last()))
    }
    private val trips = mutableListOf<Trip>()
    private val pickedOrders = mutableListOf<PickedOrder>()

    fun run(): DayResult {
        orders.forEach { simulation.schedule(it.arrivedAt, Event.OrderArrived(it)) }
        simulation.run(::handle)
        return DayResult(trips, pickedOrders)
    }

    private fun handle(event: Event) {
        when (event) {
            is Event.OrderArrived -> queue(Box(event.order, toPick = event.order.lines))
            is Event.BoxDelivered -> {
                val box = event.box
                if (box.toPick.isEmpty()) {
                    pickedOrders += PickedOrder(box.order, startedAt = box.firstTakenAt!!, readyAt = simulation.now)
                } else {
                    queue(box)
                }
            }
            is Event.PickerReturned -> {
                trips += event.trip
                val zone = zones[event.trip.picker - 1]
                zone.pickerIsFree = true
                startNextTrip(zone)
            }
        }
    }

    private fun queue(box: Box) {
        val zone = nextZone(box.toPick)
        zone.waitingBoxes.addLast(box)
        startNextTrip(zone)
    }

    private fun startNextTrip(zone: Zone) {
        if (!zone.pickerIsFree || zone.waitingBoxes.isEmpty()) return
        val box = zone.waitingBoxes.removeFirst()
        zone.pickerIsFree = false

        val (here, elsewhere) = box.toPick.partition { zoneNumber(it.aisle) == zone.picker }
        val destination = if (elsewhere.isEmpty()) warehouse.packingStation else nextZone(elsewhere).handover
        val stops = warehouse.route(here, farAisleFirst = true).map(warehouse::pointOf)

        val metresToDeliver = warehouse.walk(listOf(zone.handover) + stops + destination)
        val metresBack = warehouse.distance(destination, zone.handover)
        val deliveredAt = simulation.now + assumptions.workTime(orders = 1, items = here.size, metres = metresToDeliver)
        val returnedAt = deliveredAt + assumptions.timePerMetre * metresBack

        val delivered = box.copy(toPick = elsewhere, firstTakenAt = box.firstTakenAt ?: simulation.now)
        val trip = Trip(zone.picker, listOf(box.order), simulation.now, returnedAt, metresToDeliver + metresBack)
        simulation.schedule(deliveredAt, Event.BoxDelivered(delivered))
        simulation.schedule(returnedAt, Event.PickerReturned(trip))
    }

    /** Boxes travel towards the packing station, so the farthest zone comes first. */
    private fun nextZone(toPick: List<Location>): Zone = zones[zoneNumber(toPick.maxOf { it.aisle }) - 1]

    private fun zoneNumber(aisle: Int): Int = 1 + (aisle - 1) * assumptions.pickers / assumptions.aisles
}
