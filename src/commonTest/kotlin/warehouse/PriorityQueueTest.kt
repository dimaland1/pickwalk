package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PriorityQueueTest {
    @Test
    fun `whatever the order they were added in, elements come out sorted`() {
        val random = SeededRandom(seed = 1)
        repeat(200) { size ->
            val elements = List(size) { random.nextInt(50) } // small numbers, so that some are equal
            val queue = PriorityQueue<Int>(naturalOrder())
            elements.forEach(queue::add)

            assertEquals(elements.sorted(), List(size) { queue.poll() })
            assertNull(queue.poll())
        }
    }

    @Test
    fun `elements can be added between two removals`() {
        val queue = PriorityQueue<Int>(naturalOrder())
        queue.add(5)
        queue.add(3)

        assertEquals(3, queue.poll())
        queue.add(1)
        queue.add(9)

        assertEquals(listOf(1, 5, 9), List(3) { queue.poll() })
    }
}
