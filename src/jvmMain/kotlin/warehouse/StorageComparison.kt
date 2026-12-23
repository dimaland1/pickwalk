package warehouse

/**
 * Plays the same days with every method, for every way of storing the products. The storages were
 * chosen by looking at past orders only, never at the days they are compared on.
 */
class StorageComparison(assumptions: Assumptions, seeds: Iterable<Long>) {
    private val setting = assumptions.copy(demand = Demand.FAVOURITES)
    private val past = pastBaskets(setting)
    private val newDays = seeds.toList()
    private val storages = StorageRule.entries.associateWith { it.store(setting, past) }

    private val reports: Map<StorageRule, List<List<DayReport>>> = storages.mapValues { (_, storage) ->
        Method.entries.map { method ->
            newDays.map { seed -> DayReport(setting, method.simulate(setting, generateOrders(setting, seed, storage))) }
        }
    }

    fun asText(): String = buildString {
        appendLine("Orders ready on time, and metres walked per order")
        appendLine()
        appendLine(row("Best sellers", Method.entries.map { it.label(setting) }))
        reports.forEach { (rule, methods) ->
            appendLine(row(rule.label, methods.map { days ->
                "${percent(days.map { it.onTimeShare }.average())}  ${"%5.1f".fill(days.map { it.metresPerOrder }.average())} m"
            }))
        }
        appendLine()
        appendLine("Metres per order, one at a time    past orders   new orders")
        storages.forEach { (rule, storage) ->
            val before = metresPerOrder(past, storage)
            val after = metresPerOrder(newDays.flatMap { generateBaskets(setting, it) }, storage)
            appendLine("%-33s %10.1f m %10.1f m".fill(rule.label, before, after))
        }
        appendLine()
        val (rule, program) = listOf(StorageRule.NEAR_STATION, StorageRule.IMPROVED).map { reports.getValue(it).first() }
        val shorter = rule.zip(program).count { (byRule, byProgram) -> byProgram.metres < byRule.metres }
        appendLine("The program's storage is shorter than the one near the station on $shorter days of ${newDays.size}")
    }

    private fun metresPerOrder(baskets: List<Basket>, storage: Storage): Double {
        val warehouse = Warehouse(setting)
        return baskets.map { basket ->
            val order = Order(basket.id, basket.arrivedAt, basket.products.map(storage::locationOf))
            val stops = warehouse.route(order.items()).map { warehouse.pointOf(it.location) }
            (listOf(warehouse.packingStation) + stops + warehouse.packingStation).zipWithNext(warehouse::distance).sum()
        }.average()
    }

    private fun row(storage: String, methods: List<String>) = "%-24s".fill(storage) + methods.joinToString("") { "%23s".fill(it) }
}
