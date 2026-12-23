package warehouse

/**
 * Numbers that look random, always the same for the same seed.
 *
 * This is the algorithm of java.util.Random, written out so that it also runs in a browser. It is
 * part of Java's specification. Kotlin's own Random is allowed to give different numbers for the
 * same seed in a future version.
 */
class SeededRandom(seed: Long) {
    private var state = (seed xor MULTIPLIER) and MASK

    /** A number from 0 to [bound] - 1. */
    fun nextInt(bound: Int): Int {
        require(bound > 0) { "There is no number to choose from" }
        val bits = next31Bits()
        if (bound and (bound - 1) == 0) return ((bound.toLong() * bits) shr 31).toInt()

        // 2^31 numbers rarely divide into equal shares: the last, incomplete share is drawn again.
        var drawn = bits
        while (drawn - drawn % bound + (bound - 1) < 0) drawn = next31Bits()
        return drawn % bound
    }

    private fun next31Bits(): Int {
        state = (state * MULTIPLIER + 0xB) and MASK
        return (state ushr (48 - 31)).toInt()
    }

    private companion object {
        const val MULTIPLIER = 0x5DEECE66DL
        const val MASK = (1L shl 48) - 1
    }
}
