package warehouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DayFileTest {
    private val json = dayAsJson(tiny, seed = 1)

    @Test
    fun `the file describes the building and every method`() {
        assertTrue(json.startsWith("""{"openingHour":8,"promisedWithin":60000,"aisles":3,"positionsPerAisle":4,"""))
        Method.entries.forEach { assertTrue("\"name\":\"${it.label(tiny)}\"" in json) }
    }

    @Test
    fun `each aisle rule has its own file`() {
        assertEquals("wide-free-any.json", fileName(AisleRules()))
        assertEquals(AisleRules.ALL.size, AisleRules.ALL.map(::fileName).distinct().size)
    }

    @Test
    fun `the same seed writes the same file`() {
        assertEquals(json, dayAsJson(tiny, seed = 1))
    }
}
