package warehouse

import kotlin.system.exitProcess

private val COMPARED_SEEDS = 1L..30L

/** Without argument, compares the methods over 30 days. With a seed, details that one day. */
fun main(args: Array<String>) {
    val assumptions = Assumptions()
    if (args.isEmpty()) {
        printHeader("${COMPARED_SEEDS.count()} simulated days (seeds ${COMPARED_SEEDS.first} to ${COMPARED_SEEDS.last}), ${assumptions.pickers} pickers")
        print(Comparison(assumptions, COMPARED_SEEDS).asText())
        return
    }

    val seed = args.singleOrNull()?.toLongOrNull()
    if (seed == null) {
        System.err.println("Expected nothing, or one whole number: the seed of the day. Got: ${args.joinToString(" ")}")
        exitProcess(1)
    }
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
