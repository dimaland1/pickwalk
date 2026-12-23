package warehouse

import kotlin.time.Duration

/**
 * One day, played with every method, as JSON for the page in web/. The page only draws what is
 * written here: it decides nothing. Times are in milliseconds since opening, distances in metres.
 */
fun dayAsJson(assumptions: Assumptions, seed: Long): String {
    val orders = generateOrders(assumptions, seed)
    return obj(
        "openingHour" to assumptions.openingHour,
        "promisedWithin" to millis(assumptions.promisedWithin),
        "aisles" to assumptions.aisles,
        "positionsPerAisle" to assumptions.positionsPerAisle,
        "metresBetweenAisles" to assumptions.metresBetweenAisles,
        "metresBetweenPositions" to assumptions.metresBetweenPositions,
        "pickers" to assumptions.pickers,
        "ordersPerBatch" to assumptions.ordersPerBatch,
        "arrivals" to list(orders) { millis(it.arrivedAt) },
        "methods" to list(Method.entries) { method -> methodAsJson(method.label(assumptions), method.simulate(assumptions, orders)) },
    )
}

private fun methodAsJson(name: String, day: DayResult) = obj(
    "name" to "\"$name\"",
    "readyAt" to list(day.pickedOrders.sortedBy { it.order.id }) { millis(it.readyAt) },
    // order, x, y, from, until
    "waits" to list(day.waits) { list(listOf(it.order.id, it.place.x, it.place.y, millis(it.from), millis(it.until))) },
    "trips" to list(day.trips.sortedBy { it.startedAt }, ::tripAsJson),
)

private fun tripAsJson(trip: Trip) = obj(
    "picker" to trip.picker,
    "orders" to list(trip.orders) { it.id },
    "deliveredAt" to millis(trip.deliveredAt),
    "metres" to trip.metres,
    // time, x, y
    "path" to list(trip.path) { list(listOf(millis(it.time), it.point.x, it.point.y)) },
    // time, aisle, position
    "picks" to list(trip.picks) { list(listOf(millis(it.time), it.item.location.aisle, it.item.location.position)) },
)

private fun millis(duration: Duration) = duration.inWholeMilliseconds

private fun obj(vararg fields: Pair<String, Any>) = fields.joinToString(",", "{", "}") { (name, value) -> "\"$name\":$value" }

private fun <T> list(items: List<T>, asJson: (T) -> Any = { it as Any }) = items.joinToString(",", "[", "]") { asJson(it).toString() }
