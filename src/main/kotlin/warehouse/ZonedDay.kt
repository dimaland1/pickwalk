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
    private data class Box(val order: Order, val toPick: List<Item>, val firstTakenAt: Duration? = null)

    private data class WaitingBox(val box: Box, val since: Duration)

    private class Zone(val picker: Int, val handover: Point) {
        val waitingBoxes = ArrayDeque<WaitingBox>()
        var pickerIsFree = true
    }

    private val warehouse = Warehouse(assumptions)
    private val simulation = Simulation()
    private val traffic = Traffic(warehouse, assumptions, simulation)

    // Zone 1 is nearest the packing station. Boxes are left in front of the last aisle of a zone,
    // the first one reached when coming from farther away.
    private val zones = (1..assumptions.aisles).groupBy(::zoneNumber).map { (number, aisles) ->
        Zone(picker = number, handover = warehouse.frontOf(aisles.last()))
    }
    private val trips = mutableListOf<Trip>()
    private val waits = mutableListOf<Wait>()
    private val pickedOrders = mutableListOf<PickedOrder>()

    fun run(): DayResult {
        orders.forEach { simulation.schedule(it.arrivedAt) { queue(Box(it, toPick = it.items())) } }
        simulation.run()
        return DayResult(trips, waits, pickedOrders)
    }

    private fun boxIsDelivered(box: Box) {
        if (box.toPick.isEmpty()) {
            pickedOrders += PickedOrder(box.order, startedAt = box.firstTakenAt!!, readyAt = simulation.now)
        } else {
            queue(box)
        }
    }

    private fun pickerReturns(zone: Zone, trip: Trip) {
        trips += trip
        zone.pickerIsFree = true
        startNextTrip(zone)
    }

    private fun queue(box: Box) {
        val zone = nextZone(box.toPick)
        zone.waitingBoxes.addLast(WaitingBox(box, since = simulation.now))
        startNextTrip(zone)
    }

    private fun startNextTrip(zone: Zone) {
        if (!zone.pickerIsFree || zone.waitingBoxes.isEmpty()) return
        val (box, since) = zone.waitingBoxes.removeFirst()
        zone.pickerIsFree = false
        if (since < simulation.now) waits += Wait(box.order, zone.handover, from = since, until = simulation.now)

        val (here, elsewhere) = box.toPick.partition { zoneNumber(it.location.aisle) == zone.picker }
        val destination = if (elsewhere.isEmpty()) warehouse.packingStation else nextZone(elsewhere).handover

        val plan = Plan(warehouse, start = zone.handover)
        plan.takeBoxes(1)
        warehouse.route(here, farAisleFirst = true).forEach(plan::fetch)
        plan.goTo(destination)
        plan.handOver(1)
        plan.goTo(zone.handover)

        val delivered = box.copy(toPick = elsewhere, firstTakenAt = box.firstTakenAt ?: simulation.now)
        traffic.send(
            plan,
            onDelivery = { boxIsDelivered(delivered) },
            onReturn = { walk -> pickerReturns(zone, Trip(zone.picker, listOf(box.order), walk)) },
        )
    }

    /** Boxes travel towards the packing station, so the farthest zone comes first. */
    private fun nextZone(toPick: List<Item>): Zone = zones[zoneNumber(toPick.maxOf { it.location.aisle }) - 1]

    private fun zoneNumber(aisle: Int): Int = 1 + (aisle - 1) * assumptions.pickers / assumptions.aisles
}
