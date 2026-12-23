package warehouse

import java.util.PriorityQueue
import kotlin.time.Duration

/**
 * A discrete-event simulation engine. It knows nothing about warehouses.
 *
 * Nothing happens between two events, so the clock does not tick: it jumps straight to the next
 * event. Handling an event may schedule new ones, and the run ends when none is left.
 */
class Simulation<E> {
    /** The simulated time. */
    var now: Duration = Duration.ZERO
        private set

    private class Scheduled<E>(val time: Duration, val sequence: Long, val event: E)

    // Two events can fall at the same instant, and PriorityQueue makes no promise about ties.
    // The sequence number settles them: first scheduled, first handled. Without it, the same seed
    // could give different results.
    private val agenda = PriorityQueue<Scheduled<E>>(compareBy({ it.time }, { it.sequence }))
    private var nextSequence = 0L

    fun schedule(time: Duration, event: E) {
        require(time >= now) { "Cannot schedule an event at $time, it is already $now" }
        agenda.add(Scheduled(time, nextSequence++, event))
    }

    fun run(handle: (E) -> Unit) {
        while (true) {
            val next = agenda.poll() ?: return
            now = next.time
            handle(next.event)
        }
    }
}
