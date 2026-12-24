package warehouse

import java.io.File
import kotlin.system.exitProcess

private val COMPARED_SEEDS = 1L..30L

/** Days that were never played while the dispatcher was being designed. */
private val UNSEEN_SEEDS = 2001L..2030L

fun main(args: Array<String>) {
    val assumptions = Assumptions()
    val command = args.firstOrNull()
    val seed = command?.toLongOrNull()
    when {
        args.isEmpty() -> compare(assumptions)
        args.size == 1 && seed != null -> detail(assumptions, seed)
        args.size == 1 && command == "aisles" -> compareAisles(assumptions)
        args.size == 1 && command == "zones" -> compareZones(assumptions)
        args.size == 1 && command == "storage" -> compareStorages(assumptions)
        args.size == 1 && command == "choices" -> compareChoices(assumptions)
        command == "dispatcher" && args.size in listOf(1, 3) -> compareDispatchers(assumptions, seedsFrom(args.drop(1)) ?: UNSEEN_SEEDS)
        command == "journal" && args.size == 6 -> writeJournal(assumptions, args.drop(1))
        else -> {
            System.err.println(
                """
                Expected one of:
                  (nothing)       compare the methods over 30 days
                  <seed>          one day in detail
                  aisles          compare them again with other rules in the aisles
                  zones           compare one and two pickers per zone
                  storage         compare ways of storing the best sellers
                  choices         compare ways of choosing the route and the orders of a trip
                  dispatcher      compare the dispatcher with simpler rules, on days it was not designed on
                  dispatcher <first seed> <last seed>
                                  the same on other days
                  journal <first seed> <last seed> <oldest|nearby|dispatcher> <orders in %> <folder>
                                  write everything that happened on these days as CSV files
                """.trimIndent(),
            )
            exitProcess(1)
        }
    }
}

private fun compare(assumptions: Assumptions) {
    printHeader("${COMPARED_SEEDS.count()} simulated days (seeds ${COMPARED_SEEDS.first} to ${COMPARED_SEEDS.last}), ${assumptions.pickers} pickers")
    print(Comparison(assumptions, COMPARED_SEEDS).asText())
}

private fun compareAisles(assumptions: Assumptions) {
    printHeader("${COMPARED_SEEDS.count()} simulated days for each rule, ${assumptions.pickers} pickers")
    print(AisleComparison(assumptions, COMPARED_SEEDS).asText())
}

private fun compareZones(assumptions: Assumptions) {
    printHeader("${COMPARED_SEEDS.count()} simulated days for each line")
    for (pickers in listOf(4, 6)) println(ZoneComparison(assumptions.copy(pickers = pickers), COMPARED_SEEDS).asText())
}

private fun compareStorages(assumptions: Assumptions) {
    printHeader("${COMPARED_SEEDS.count()} simulated days for each storage, ${assumptions.pickers} pickers, a fifth of the products make most of the sales")
    print(StorageComparison(assumptions, COMPARED_SEEDS).asText())
}

private fun compareChoices(assumptions: Assumptions) {
    printHeader("${COMPARED_SEEDS.count()} simulated days for each choice, ${assumptions.pickers} pickers: orders ready on time, metres per order, arrival to ready")
    val busy = assumptions.withOrders(150)
    for ((title, setting) in listOf("Usual days" to assumptions, "Busy days, half as many orders again" to busy)) {
        println(title)
        println(ChoiceComparison(setting, COMPARED_SEEDS).asText())
    }
}

private fun compareDispatchers(assumptions: Assumptions, seeds: LongRange) {
    printHeader("${seeds.count()} simulated days (seeds ${seeds.first} to ${seeds.last}), ${assumptions.pickers} pickers, up to ${assumptions.ordersPerBatch} orders per trip, shortest route")
    for (percent in listOf(100, 150, 175)) {
        println("$percent % of the usual orders")
        println(DispatcherComparison(assumptions.withOrders(percent), seeds).asText())
    }
}

private fun writeJournal(assumptions: Assumptions, args: List<String>) {
    val seeds = seedsFrom(args.take(2)) ?: error("Expected two seeds, the first one not after the last one")
    val setting = assumptions.withOrders(args[3].toInt()).copy(batching = Batching.valueOf(args[2].uppercase()), route = RouteRule.SHORTEST)
    val days = seeds.map { PlayedDay(it, Method.BATCHES, Method.BATCHES.simulate(setting, generateOrders(setting, it))) }
    val folder = File(args[4]).apply { mkdirs() }
    Journal(setting, days).files().forEach { (name, content) -> File(folder, name).writeText(content) }
    println("${days.size} days written to $folder")
}

private fun seedsFrom(args: List<String>): LongRange? {
    if (args.size != 2) return null
    val (first, last) = args.map { it.toLongOrNull() ?: return null }
    return if (first <= last) first..last else null
}

private fun detail(assumptions: Assumptions, seed: Long) {
    printHeader("One simulated day, seed $seed, ${assumptions.pickers} pickers")
    val orders = generateOrders(assumptions, seed)
    Method.entries.forEach { method ->
        println("=== ${method.label(assumptions)} ===")
        println(DayReport(assumptions, method.simulate(assumptions, orders)).asText())
    }
}

private fun printHeader(title: String) {
    println(title)
    println("Every setting is an assumption (see Assumptions.kt), not data from a real warehouse.")
    println()
}
