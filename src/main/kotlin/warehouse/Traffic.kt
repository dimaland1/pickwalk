package warehouse

import kotlin.math.sign
import kotlin.time.Duration

/**
 * Lets the pickers walk, and keeps the rules of the aisles.
 *
 * A picker only depends on the others inside an aisle. So a walk moves on by itself up to the next
 * aisle, and asks to enter when it gets there. Whoever enters first is never held up by those who
 * come later: the whole way through the aisle is known as soon as a picker enters it.
 */
class Traffic(private val warehouse: Warehouse, private val assumptions: Assumptions, private val simulation: Simulation) {
    private val rules = assumptions.aisleRules

    private inner class Aisle {
        var pickersInside = 0
        val waitingToEnter = ArrayDeque<Walker>()

        /** For each metre of the aisle, when the last picker got there. */
        val reachedAt = Array(warehouse.backCorridor + 1) { Duration.ZERO }
    }

    private class Walker(plan: Plan, val walk: Walk, val onDelivery: () -> Unit, val onReturn: (Walk) -> Unit) {
        val steps = ArrayDeque(plan.steps)
    }

    private val aisles = List(assumptions.aisles) { Aisle() }

    /** Sends a picker off now. [onDelivery] happens when the boxes are handed over, [onReturn] at the end of the plan. */
    fun send(plan: Plan, onDelivery: () -> Unit = {}, onReturn: (Walk) -> Unit) =
        goOn(Walker(plan, Walk(assumptions, plan.start, startedAt = simulation.now), onDelivery, onReturn))

    private fun goOn(walker: Walker) {
        val walk = walker.walk
        while (walker.steps.isNotEmpty()) {
            val step = walker.steps.first()
            if (step is Plan.Step.Move && step.to.y != walk.place.y) {
                simulation.schedule(walk.now) { askToEnter(walker) }
                return
            }
            perform(walker.steps.removeFirst(), walker)
        }
        simulation.schedule(walk.now) { walker.onReturn(walk) }
    }

    private fun askToEnter(walker: Walker) {
        val aisle = aisleOf(walker)
        val isFull = rules.maxPickers != null && aisle.pickersInside >= rules.maxPickers
        if (isFull) aisle.waitingToEnter.addLast(walker) else enter(aisle, walker)
    }

    private fun enter(aisle: Aisle, walker: Walker) {
        aisle.pickersInside++
        walker.walk.standUntil(simulation.now)
        do perform(walker.steps.removeFirst(), walker) while (!warehouse.isInCorridor(walker.walk.place))
        simulation.schedule(walker.walk.now) {
            aisle.pickersInside--
            aisle.waitingToEnter.removeFirstOrNull()?.let { enter(aisle, it) }
            goOn(walker)
        }
    }

    private fun perform(step: Plan.Step, walker: Walker) {
        val walk = walker.walk
        when (step) {
            is Plan.Step.TakeBoxes -> walk.takeBoxes(step.count)
            is Plan.Step.Fetch -> walk.fetch(step.item)
            is Plan.Step.HandOver -> {
                walk.handOver(step.count)
                simulation.schedule(walk.now, walker.onDelivery)
            }
            is Plan.Step.Move ->
                if (rules.canPass || step.to.y == walk.place.y) walk.moveTo(step.to) else follow(aisleOf(walker), walk, step.to)
        }
    }

    /** In a narrow aisle, a picker takes one more metre only when the one ahead is far enough. */
    private fun follow(aisle: Aisle, walk: Walk, destination: Point) {
        val direction = (destination.y - walk.place.y).sign
        while (walk.place != destination) {
            val next = walk.place.y + direction
            val ahead = (next + direction * assumptions.metresBetweenPickers).coerceIn(0, warehouse.backCorridor)
            walk.standUntil(aisle.reachedAt[ahead] - assumptions.timePerMetre)
            walk.moveTo(walk.place.copy(y = next))
            aisle.reachedAt[next] = walk.now
        }
    }

    private fun aisleOf(walker: Walker) = aisles[warehouse.aisleAt(walker.walk.place) - 1]
}
