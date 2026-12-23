package warehouse

/**
 * How pickers share an aisle. The two corridors are always wide enough for everyone.
 *
 * [canPass]: the aisle is wide, pickers overtake and cross each other freely.
 * [oneWay]: odd aisles are walked from front to back, even ones from back to front.
 * [maxPickers]: how many may be in the same aisle; the next ones wait at its entrance.
 */
data class AisleRules(val canPass: Boolean = true, val oneWay: Boolean = false, val maxPickers: Int? = null) {
    init {
        require(maxPickers == null || maxPickers > 0) { "Nobody could enter an aisle" }
        require(canPass || oneWay || maxPickers == 1) { "Two pickers could meet face to face in a narrow aisle, and stay there" }
    }

    companion object {
        /** Every combination that makes sense. Alone in an aisle, its width makes no difference: only the wide one is kept. */
        val ALL: List<AisleRules> = listOf(
            AisleRules(),
            AisleRules(maxPickers = 2),
            AisleRules(maxPickers = 1),
            AisleRules(oneWay = true),
            AisleRules(oneWay = true, maxPickers = 2),
            AisleRules(oneWay = true, maxPickers = 1),
            AisleRules(canPass = false, oneWay = true),
            AisleRules(canPass = false, oneWay = true, maxPickers = 2),
        )
    }
}
