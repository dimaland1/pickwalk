package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DayJsonTest {
    private val json = dayAsJson(tiny, seed = 1)

    @Test
    fun `the text describes the building and every method`() {
        assertTrue(json.startsWith("""{"openingHour":8,"promisedWithin":60000,"aisles":3,"positionsPerAisle":4,"""))
        Method.entries.forEach { assertTrue("\"name\":\"${it.label(tiny)}\"" in json) }
    }

    @Test
    fun `the same seed writes the same text`() {
        assertEquals(json, dayAsJson(tiny, seed = 1))
    }
}
