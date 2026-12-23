package warehouse

/**
 * Always gives back the smallest element first. Java has one, browsers do not.
 *
 * It is a binary heap: a tree stored in a list, where the children of the element at i are at
 * 2i + 1 and 2i + 2, and no parent is larger than its children. The smallest is then always at the
 * top, and adding or removing only touches one branch.
 */
class PriorityQueue<T>(private val order: Comparator<T>) {
    private val heap = mutableListOf<T>()

    fun add(element: T) {
        heap += element
        var child = heap.lastIndex
        while (child > 0) {
            val parent = (child - 1) / 2
            if (order.compare(heap[parent], heap[child]) <= 0) return
            swap(parent, child)
            child = parent
        }
    }

    /** Removes the smallest element, or gives null when the queue is empty. */
    fun poll(): T? {
        if (heap.isEmpty()) return null
        swap(0, heap.lastIndex)
        val smallest = heap.removeAt(heap.lastIndex)
        var parent = 0
        while (true) {
            val child = listOf(2 * parent + 1, 2 * parent + 2).filter { it < heap.size }
                .minWithOrNull { a, b -> order.compare(heap[a], heap[b]) } ?: break
            if (order.compare(heap[parent], heap[child]) <= 0) break
            swap(parent, child)
            parent = child
        }
        return smallest
    }

    private fun swap(i: Int, j: Int) {
        val moved = heap[i]
        heap[i] = heap[j]
        heap[j] = moved
    }
}
