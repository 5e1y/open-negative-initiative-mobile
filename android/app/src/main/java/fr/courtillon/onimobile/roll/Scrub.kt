package fr.courtillon.onimobile.roll

/**
 * The photos asked to open, the latest winning: each ask takes a token, and an open's completion moves the selection,
 * the strip or the stage only while its token is still the latest.
 */
class Asks {
    private val count = java.util.concurrent.atomic.AtomicInteger()

    /** A new ask: every one before it is stale from now on. */
    fun ask(): Int = count.incrementAndGet()

    /** The latest ask's token. */
    fun latest(): Int = count.get()

    /** Whether the ask holding `token` is still the latest; read from any thread. */
    fun current(token: Int): Boolean = token == count.get()

    /** `f` run only while the ask holding `token` is the latest: work queued for a photo left never starts. */
    fun <T> whileCurrent(token: Int, f: () -> T): T? = if (current(token)) f() else null
}

/** The last `capacity` pictures kept, by photo, the least lately used let go first. */
class Recent<T>(private val capacity: Int) {
    private val held = object : LinkedHashMap<Int, T>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, T>?): Boolean = size > capacity
    }

    operator fun get(i: Int): T? = synchronized(held) { held[i] }

    operator fun set(i: Int, value: T) = synchronized(held) { held[i] = value }

    fun remove(i: Int) = synchronized(held) { held.remove(i) }

    fun clear() = synchronized(held) { held.clear() }
}
