package warehouse

import com.sun.net.httpserver.SimpleFileServer
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.system.exitProcess

private val COMPARED_SEEDS = 1L..30L

// Of these 30 days, the one closest to the average for one order at a time.
private const val TYPICAL_SEED = 22L

private const val PORT = 8000
private val WEB_FOLDER = File("web")
private val DAYS_FOLDER = File(WEB_FOLDER, "days")

fun main(args: Array<String>) {
    val assumptions = Assumptions()
    val command = args.firstOrNull()
    val seed = args.lastOrNull()?.toLongOrNull()
    when {
        args.isEmpty() -> compare(assumptions)
        args.size == 1 && seed != null -> detail(assumptions, seed)
        args.size == 1 && command == "aisles" -> compareAisles(assumptions)
        command == "export" && isSeedOrNothing(args.drop(1)) -> export(assumptions, seed ?: TYPICAL_SEED)
        command == "view" && isSeedOrNothing(args.drop(1)) -> view(assumptions, seed ?: TYPICAL_SEED)
        else -> {
            System.err.println(
                """
                Expected one of:
                  (nothing)       compare the methods over 30 days
                  <seed>          one day in detail
                  aisles          compare them again with other rules in the aisles
                  view [seed]     watch one day in the browser
                  export [seed]   only write that day to $DAYS_FOLDER
                """.trimIndent(),
            )
            exitProcess(1)
        }
    }
}

private fun isSeedOrNothing(rest: List<String>) = rest.isEmpty() || rest.size == 1 && rest[0].toLongOrNull() != null

private fun compare(assumptions: Assumptions) {
    printHeader("${COMPARED_SEEDS.count()} simulated days (seeds ${COMPARED_SEEDS.first} to ${COMPARED_SEEDS.last}), ${assumptions.pickers} pickers")
    print(Comparison(assumptions, COMPARED_SEEDS).asText())
}

private fun compareAisles(assumptions: Assumptions) {
    printHeader("${COMPARED_SEEDS.count()} simulated days for each rule, ${assumptions.pickers} pickers")
    print(AisleComparison(assumptions, COMPARED_SEEDS).asText())
}

private fun detail(assumptions: Assumptions, seed: Long) {
    printHeader("One simulated day, seed $seed, ${assumptions.pickers} pickers")
    val orders = generateOrders(assumptions, seed)
    Method.entries.forEach { method ->
        println("=== ${method.label(assumptions)} ===")
        println(DayReport(assumptions, method.simulate(assumptions, orders)).asText())
    }
}

private fun export(assumptions: Assumptions, seed: Long) {
    writeDayFiles(DAYS_FOLDER, assumptions, seed)
    println("Day $seed written to $DAYS_FOLDER, once for each of the ${AisleRules.ALL.size} aisle rules")
}

/** Serves the page on this computer only, until the program is stopped. */
private fun view(assumptions: Assumptions, seed: Long) {
    export(assumptions, seed)
    val address = InetSocketAddress(InetAddress.getLoopbackAddress(), PORT)
    SimpleFileServer.createFileServer(address, WEB_FOLDER.absoluteFile.toPath(), SimpleFileServer.OutputLevel.NONE).start()
    println("Open http://localhost:$PORT (Ctrl+C to stop)")
}

private fun printHeader(title: String) {
    println(title)
    println("Every setting is an assumption (see Assumptions.kt), not data from a real warehouse.")
    println()
}
