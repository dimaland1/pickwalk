package warehouse

import java.util.PriorityQueue
import kotlin.time.Duration

/**
 * A discrete-event simulation engine. It knows nothing about warehouses.
 *
 * An event is something to do at a given time. Nothing happens between two events, so the clock
 * does not tick: it jumps straight to the next one. An event may schedule new ones, and the run
 * ends when none is left.
 */
class Simulation {
    /** The simulated time. */
    var now: Duration = Duration.ZERO
        private set

    private class Event(val time: Duration, val sequence: Long, val action: () -> Unit)

    // Two events can fall at the same instant, and PriorityQueue makes no promise about ties.
    // The sequence number settles them: first scheduled, first handled. Without it, the same seed
    // could give different results.
    private val agenda = PriorityQueue<Event>(compareBy({ it.time }, { it.sequence }))
    private var nextSequence = 0L

    fun schedule(time: Duration, action: () -> Unit) {
        require(time >= now) { "Cannot schedule an event at $time, it is already $now" }
        agenda.add(Event(time, nextSequence++, action))
    }

    fun run() {
        while (true) {
            val next = agenda.poll() ?: return
            now = next.time
            next.action()
        }
    }
}
