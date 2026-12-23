package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds

/** Two pickers who need the same shelf, 2 m up aisle 1, ten seconds apart. */
class TrafficTest {
    private val first = Order(id = 1, arrivedAt = 0.seconds, lines = listOf(near))
    private val second = Order(id = 2, arrivedAt = 10.seconds, lines = listOf(near))

    private fun run(rules: AisleRules) =
        WarehouseDay(tiny.copy(pickers = 2, aisleRules = rules), listOf(first, second), ordersPerTrip = 1).run()

    private fun readyTimes(rules: AisleRules) = run(rules).pickedOrders.map { it.readyAt }

    @Test
    fun `in a wide aisle nobody holds anybody up`() {
        assertEquals(listOf(44.seconds, 54.seconds), readyTimes(AisleRules()))
    }

    @Test
    fun `when the aisle is full, the next picker waits at its entrance`() {
        // Picker 1 is in the aisle from 15 to 29 s. Picker 2 is at the entrance at 25 s: 4 s lost.
        val day = run(AisleRules(maxPickers = 1))

        assertEquals(listOf(44.seconds, 58.seconds), day.pickedOrders.map { it.readyAt })
        assertEquals(
            listOf(Moment(10.seconds, Point(0, 0)), Moment(25.seconds, Point(0, 0)), Moment(29.seconds, Point(0, 0)), Moment(31.seconds, Point(0, 2))),
            day.trips[1].path.take(4),
        )
    }

    @Test
    fun `two at once is enough for two pickers`() {
        assertEquals(readyTimes(AisleRules()), readyTimes(AisleRules(maxPickers = 2)))
    }

    @Test
    fun `in one-way aisles the picker comes home by the next one`() {
        val day = run(AisleRules(oneWay = true))

        // 5 m up aisle 1, 3 m along the back, 5 m down aisle 2, 3 m along the front: 16 m instead of 4.
        assertEquals(listOf(16, 16), day.trips.map { it.metres })
        assertEquals(listOf(56.seconds, 66.seconds), day.pickedOrders.map { it.readyAt })
    }

    @Test
    fun `in a narrow aisle a picker stays behind the one who is picking`() {
        // Picker 1 stands at 2 m until 27 s and is at 3 m at 28 s. Picker 2, two metres behind, can
        // only be at 1 m then, instead of 26 s: 2 s lost, up to the end of the trip.
        assertEquals(listOf(56.seconds, 68.seconds), readyTimes(AisleRules(canPass = false, oneWay = true)))
    }

    @Test
    fun `pickers cannot meet face to face in a narrow aisle`() {
        assertFailsWith<IllegalArgumentException> { AisleRules(canPass = false) }
        assertFailsWith<IllegalArgumentException> { AisleRules(canPass = false, maxPickers = 2) }
        AisleRules(canPass = false, maxPickers = 1)
    }

    @Test
    fun `a one-way path never goes against the direction of an aisle`() {
        val oneWay = Warehouse(tiny.copy(aisleRules = AisleRules(oneWay = true)))

        // Aisle 2 is walked from the back: up aisle 1, along the back, then down to 2 m.
        assertEquals(listOf(Point(0, 5), Point(3, 5), Point(3, 2)), oneWay.path(oneWay.packingStation, Point(3, 2)))
        // From aisle 1 to aisle 3, both going up: down aisle 2 in between.
        assertEquals(listOf(Point(0, 5), Point(3, 5), Point(3, 0), Point(6, 0), Point(6, 1)), oneWay.path(Point(0, 2), Point(6, 1)))
    }
}
