package warehouse

/** The ways of organising the pickers that can be compared. */
enum class Method {
    ONE_AT_A_TIME,
    BATCHES,
    ZONES;

    fun label(assumptions: Assumptions): String = when (this) {
        ONE_AT_A_TIME -> "One order at a time"
        BATCHES -> "Up to ${assumptions.ordersPerBatch} orders a trip"
        ZONES -> if (assumptions.pickersPerZone == 1) "One zone per picker" else "${assumptions.pickersPerZone} pickers per zone"
    }

    fun simulate(assumptions: Assumptions, orders: List<Order>): DayResult = when (this) {
        ONE_AT_A_TIME -> WarehouseDay(assumptions, orders, ordersPerTrip = 1).run()
        BATCHES -> WarehouseDay(assumptions, orders, ordersPerTrip = assumptions.ordersPerBatch).run()
        ZONES -> ZonedDay(assumptions, orders).run()
    }
}
