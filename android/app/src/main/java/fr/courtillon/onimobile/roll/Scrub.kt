package fr.courtillon.onimobile.roll

/**
 * The photos asked to open, the latest winning: each ask takes a token, and an open's completion moves the selection,
 * the strip or the stage only while its token is still the latest.
 */
class Asks {
    private var count = 0

    /** A new ask: every one before it is stale from now on. */
    fun ask(): Int = ++count

    /** Whether the ask holding `token` is still the latest. */
    fun current(token: Int): Boolean = token == count
}

/** The last `capacity` pictures read while the strip scrubs, by photo, the least lately used let go first. */
class Recent<T>(private val capacity: Int) {
    private val held = object : LinkedHashMap<Int, T>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, T>?): Boolean = size > capacity
    }

    operator fun get(i: Int): T? = synchronized(held) { held[i] }

    operator fun set(i: Int, value: T) = synchronized(held) { held[i] = value }

    fun remove(i: Int) = synchronized(held) { held.remove(i) }

    fun clear() = synchronized(held) { held.clear() }
}
