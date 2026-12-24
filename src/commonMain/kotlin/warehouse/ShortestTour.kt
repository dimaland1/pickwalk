package warehouse

/**
 * The shortest tour from the packing station through all the [items] and back, when aisles can be
 * walked both ways. H. D. Ratliff and A. S. Rosenthal published this method in 1983.
 *
 * It decides aisle after aisle, from the station to the farthest one needed. There are only a few
 * ways to walk an aisle ([Inside]) and a few ways for the tour to go on to the next one
 * ([Crossing]). What happens farther away only depends on the crossing, not on what came before
 * it. So for each crossing, only the shortest beginning is kept.
 */
class ShortestTour(private val warehouse: Warehouse, private val items: List<Item>) {
    /** How many times the tour walks the front and the back corridor between two aisles. */
    private enum class Crossing(val front: Int, val back: Int) {
        NONE(0, 0),
        ONE_LOOP(1, 1), // out by one corridor, home by the other
        FRONT_ONLY(2, 0),
        BACK_ONLY(0, 2),
        BOTH_JOINED(2, 2),
        BOTH_APART(2, 2), // the front and the back are two pieces, to be joined in an aisle farther away
    }

    /** How to walk an aisle, and how many times this goes through its front and its back end. */
    private enum class Inside(val front: Int, val back: Int) {
        NOT_AT_ALL(0, 0),
        FROM_FRONT(2, 0), // in and out by the same end
        FROM_BACK(0, 2),
        FROM_BOTH(2, 2), // which skips the widest gap between two items
        THROUGH(1, 1),
        THROUGH_TWICE(2, 2),
    }

    /** One decision: how the tour reaches an aisle, walks it and goes on. */
    private class Step(val previous: Crossing, val inside: Inside, val next: Crossing)

    private val length = warehouse.backCorridor
    private val lastAisle = items.maxOf { it.location.aisle }
    private val itemsByAisle = arrayOfNulls<MutableList<Item>>(lastAisle + 1).also { aisles ->
        for (item in items) (aisles[item.location.aisle] ?: mutableListOf<Item>().also { aisles[item.location.aisle] = it }).add(item)
        for (inAisle in aisles) inAisle?.sortBy { it.location.position }
    }

    /** For each aisle and each crossing after it, the last step of the shortest beginning. */
    private val chosen = Array(lastAisle + 1) { arrayOfNulls<Step>(Crossing.entries.size) }

    val metres: Int = findBest()

    /** The items in the order of the tour. */
    val route: List<Item> by lazy { walk(stretches()) }

    private fun findBest(): Int {
        var before = IntArray(Crossing.entries.size) { UNREACHED }
        before[Crossing.NONE.ordinal] = 0
        for (aisle in 1..lastAisle) {
            val inside = metresInside(itemsByAisle[aisle])
            val corridor = warehouse.frontOf(aisle + 1).x - warehouse.frontOf(aisle).x
            val after = IntArray(Crossing.entries.size) { UNREACHED }
            for (step in if (aisle == 1) FIRST_STEPS else STEPS) {
                if ((step.next == Crossing.NONE) != (aisle == lastAisle)) continue
                val metres = before[step.previous.ordinal] + inside[step.inside.ordinal] + corridor * (step.next.front + step.next.back)
                if (metres < after[step.next.ordinal]) {
                    after[step.next.ordinal] = metres
                    chosen[aisle][step.next.ordinal] = step
                }
            }
            before = after
        }
        return before[Crossing.NONE.ordinal]
    }

    /** The metres for each way to walk an aisle, [UNREACHED] when it does not pass by all its items. */
    private fun metresInside(items: List<Item>?): IntArray {
        val metres = IntArray(Inside.entries.size) { UNREACHED }
        metres[Inside.THROUGH.ordinal] = length
        metres[Inside.THROUGH_TWICE.ordinal] = 2 * length
        if (items == null) metres[Inside.NOT_AT_ALL.ordinal] = 0 else {
            metres[Inside.FROM_FRONT.ordinal] = 2 * height(items.last())
            metres[Inside.FROM_BACK.ordinal] = 2 * (length - height(items.first()))
            if (items.size > 1) {
                val afterGap = afterWidestGap(items)
                metres[Inside.FROM_BOTH.ordinal] = 2 * (length - height(items[afterGap]) + height(items[afterGap - 1]))
            }
        }
        return metres
    }

    private fun height(item: Item) = warehouse.pointOf(item.location).y

    private fun afterWidestGap(items: List<Item>): Int = (1..<items.size).maxBy { height(items[it]) - height(items[it - 1]) }

    /** A part of the tour between two corners, and the items on the way. */
    private class Stretch(val from: Point, val to: Point, val items: List<Item> = emptyList()) {
        var walked = false
    }

    private fun stretches(): List<Stretch> = buildList {
        var next = Crossing.NONE
        for (aisle in lastAisle downTo 1) {
            val step = chosen[aisle][next.ordinal]!!
            val here = itemsByAisle[aisle].orEmpty()
            val front = warehouse.frontOf(aisle)
            val back = front.copy(y = length)
            when (step.inside) {
                Inside.NOT_AT_ALL -> {}
                Inside.FROM_FRONT -> add(Stretch(front, front, here))
                Inside.FROM_BACK -> add(Stretch(back, back, here.reversed()))
                Inside.FROM_BOTH -> {
                    val afterGap = afterWidestGap(here)
                    add(Stretch(front, front, here.take(afterGap)))
                    add(Stretch(back, back, here.drop(afterGap).reversed()))
                }
                Inside.THROUGH -> add(Stretch(front, back, here))
                Inside.THROUGH_TWICE -> {
                    add(Stretch(front, back, here))
                    add(Stretch(front, back))
                }
            }
            val nextX = warehouse.frontOf(aisle + 1).x
            repeat(next.front) { add(Stretch(front, front.copy(x = nextX))) }
            repeat(next.back) { add(Stretch(back, back.copy(x = nextX))) }
            next = step.previous
        }
    }

    /**
     * Puts the stretches end to end, each one walked once. From a corner, follow any stretch not
     * walked yet, and so on until stuck. What was left aside on the way is inserted where it starts.
     */
    private fun walk(stretches: List<Stretch>): List<Item> {
        val tour = ArrayDeque<Item>()
        fun leave(corner: Point) {
            for (stretch in stretches) {
                if (stretch.walked || corner != stretch.from && corner != stretch.to) continue
                stretch.walked = true
                leave(if (corner == stretch.from) stretch.to else stretch.from)
                val items = if (corner == stretch.from) stretch.items else stretch.items.reversed()
                items.asReversed().forEach(tour::addFirst)
            }
        }
        leave(warehouse.packingStation)
        return tour
    }

    private companion object {
        /** Far more than any tour, and small enough to be added up without overflowing. */
        const val UNREACHED = 100_000_000

        /** All the steps that can be part of one tour. */
        val STEPS = Crossing.entries.flatMap { previous ->
            Inside.entries.flatMap { inside -> Crossing.entries.map { next -> Step(previous, inside, next) } }
        }.filter { it.previous != Crossing.NONE && fits(it) }

        /** The station is in front of the first aisle, so the tour has to go there. */
        val FIRST_STEPS = Inside.entries.flatMap { inside -> Crossing.entries.map { Step(Crossing.NONE, inside, it) } }
            .filter { it.inside.front + it.next.front > 0 && fits(it) }

        /** Every corner must be left as often as it is reached, and no piece may be cut off from the rest. */
        fun fits(step: Step): Boolean {
            val (previous, inside, next) = Triple(step.previous, step.inside, step.next)
            val front = previous.front + inside.front + next.front
            val back = previous.back + inside.back + next.back
            if (front % 2 != 0 || back % 2 != 0) return false

            val joined = inside == Inside.THROUGH || inside == Inside.THROUGH_TWICE || previous == Crossing.ONE_LOOP || previous == Crossing.BOTH_JOINED
            return if (joined) next != Crossing.BOTH_APART else (front > 0 && back > 0) == (next == Crossing.BOTH_APART)
        }
    }
}
