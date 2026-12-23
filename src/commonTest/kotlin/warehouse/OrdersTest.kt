package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class OrdersTest {
    private val assumptions = Assumptions()
    private val orders = generateOrders(assumptions, seed = 1)

    @Test
    fun `the same seed gives the same orders, another seed gives others`() {
        assertEquals(orders, generateOrders(assumptions, seed = 1))
        assertNotEquals(orders, generateOrders(assumptions, seed = 2))
    }

    @Test
    fun `each hour receives the number of orders written in the assumptions`() {
        val countByHour = orders.groupingBy { it.arrivedAt.inWholeHours.toInt() }.eachCount()

        assertEquals(assumptions.ordersPerHour, assumptions.ordersPerHour.indices.map { countByHour[it] })
    }

    @Test
    fun `orders are numbered in order of arrival`() {
        assertEquals((1..540).toList(), orders.map { it.id })
        assertEquals(orders.map { it.arrivedAt }.sorted(), orders.map { it.arrivedAt })
    }

    @Test
    fun `an order asks for one to five different products that exist`() {
        assertEquals(setOf(1, 2, 3, 4, 5), orders.map { it.lines.size }.toSet())
        orders.forEach { order ->
            assertEquals(order.lines.size, order.lines.toSet().size)
            assertTrue(order.lines.all { it.aisle in 1..12 && it.position in 1..30 })
        }
    }
}
