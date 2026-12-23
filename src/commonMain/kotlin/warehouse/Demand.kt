package warehouse

/** Which products customers ask for. */
enum class Demand {
    /** Every product is equally likely. */
    EQUAL,

    /** A fifth of the products make about four fifths of the sales. The favourites are the same every day. */
    FAVOURITES;

    /** A way to draw one product at random. */
    fun of(assumptions: Assumptions): (SeededRandom) -> Int = when (this) {
        EQUAL -> { random -> random.nextInt(assumptions.aisles) * assumptions.positionsPerAisle + random.nextInt(assumptions.positionsPerAisle) }
        FAVOURITES -> favourites(assumptions.products)
    }

    /**
     * The best seller gets the most tickets in a lottery, the next one a little fewer, and so on.
     * Product numbers are shuffled first, or the favourites would all be neighbours.
     */
    private fun favourites(products: Int): (SeededRandom) -> Int {
        val bestSellersFirst = (0..<products).toMutableList()
        val shuffler = SeededRandom(FAVOURITES_SEED)
        for (last in products - 1 downTo 1) {
            val other = shuffler.nextInt(last + 1)
            bestSellersFirst[last] = bestSellersFirst[other].also { bestSellersFirst[other] = bestSellersFirst[last] }
        }

        val lastTicket = IntArray(products)
        var tickets = 0
        for (rank in 0..<products) {
            tickets += 1_000_000_000 / ((rank + 21) * (rank + 21))
            lastTicket[rank] = tickets
        }
        return { random ->
            val ticket = random.nextInt(tickets)
            bestSellersFirst[lastTicket.indexOfFirst { ticket < it }]
        }
    }
}

private const val FAVOURITES_SEED = 2026L
