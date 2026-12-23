package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals

class ComparisonTest {
    private val assumptions = Assumptions()

    @Test
    fun `differences are taken day by day against one order at a time`() {
        val comparison = Comparison(assumptions, seeds = listOf(1, 2))
        fun metres(method: Method, seed: Long) =
            DayReport(assumptions, method.simulate(assumptions, generateOrders(assumptions, seed))).metres

        assertEquals(
            listOf(1L, 2L).map { (metres(Method.BATCHES, it) - metres(Method.ONE_AT_A_TIME, it)).toDouble() },
            comparison.differences(Method.BATCHES) { it.metres.toDouble() },
        )
    }
}
