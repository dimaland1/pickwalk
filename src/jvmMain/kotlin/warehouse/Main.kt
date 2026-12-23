package warehouse

import kotlin.system.exitProcess

private val COMPARED_SEEDS = 1L..30L

fun main(args: Array<String>) {
    val assumptions = Assumptions()
    val command = args.firstOrNull()
    val seed = command?.toLongOrNull()
    when {
        args.isEmpty() -> compare(assumptions)
        args.size == 1 && seed != null -> detail(assumptions, seed)
        args.size == 1 && command == "aisles" -> compareAisles(assumptions)
        args.size == 1 && command == "storage" -> compareStorages(assumptions)
        else -> {
            System.err.println(
                """
                Expected one of:
                  (nothing)       compare the methods over 30 days
                  <seed>          one day in detail
                  aisles          compare them again with other rules in the aisles
                  storage         compare ways of storing the best sellers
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

private fun compareStorages(assumptions: Assumptions) {
    printHeader("${COMPARED_SEEDS.count()} simulated days for each storage, ${assumptions.pickers} pickers, a fifth of the products make most of the sales")
    print(StorageComparison(assumptions, COMPARED_SEEDS).asText())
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
