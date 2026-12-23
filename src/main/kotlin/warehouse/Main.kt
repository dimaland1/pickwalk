package warehouse

import kotlin.system.exitProcess

private const val DEFAULT_SEED = 1L

/** Simulates one day and prints its summary. The only argument is the seed, a whole number. */
fun main(args: Array<String>) {
    val seed = if (args.isEmpty()) DEFAULT_SEED else args.singleOrNull()?.toLongOrNull()
    if (seed == null) {
        System.err.println("Expected one whole number, the seed. Got: ${args.joinToString(" ")}")
        exitProcess(1)
    }

    val assumptions = Assumptions()
    val orders = generateOrders(assumptions, seed)
    val pickedOrders = WarehouseDay(assumptions, orders).run()

    println("One simulated day, seed $seed, ${assumptions.pickers} pickers, one order at a time")
    println("Every setting is an assumption (see Assumptions.kt), not data from a real warehouse.")
    println()
    print(DayReport(assumptions, pickedOrders).asText())
}
