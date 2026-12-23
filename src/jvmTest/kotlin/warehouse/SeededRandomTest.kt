package warehouse

import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class SeededRandomTest {
    @Test
    fun `the numbers are those of Java, whatever the seed and the bound`() {
        val bounds = listOf(1, 2, 5, 12, 30, 64, 3_600_000, 1_500_000_000, Int.MAX_VALUE)
        for (seed in listOf(0L, 1L, 22L, -7L, Long.MAX_VALUE, Long.MIN_VALUE)) {
            val java = Random(seed)
            val ours = SeededRandom(seed)
            repeat(2_000) { assertEquals(java.nextInt(bounds[it % bounds.size]), ours.nextInt(bounds[it % bounds.size])) }
        }
    }
}
