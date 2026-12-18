package fr.courtillon.onimobile.ds

/**
 * A slow hand's fine mode: entered once its gain has stayed under `FineStyle.enter` for `holdMs`, left as it passes
 * `leave`, so it never flickers between the two. Pure Kotlin: `clock` reads milliseconds.
 */
class Fine(private val clock: () -> Long) {
    var on = false
        private set
    /** Since when the gain has stayed slow, none while it is not. */
    private var since: Long? = null

    /** The hand moved at `gain`, 1 its travel whole; whether it is fine now. */
    fun feed(gain: Float): Boolean {
        val t = clock()
        when {
            on -> if (gain > FineStyle.leave) reset()
            gain < FineStyle.enter -> {
                val from = since ?: t.also { since = it }
                if (t - from >= FineStyle.holdMs) on = true
            }
            else -> since = null
        }
        return on
    }

    /** A hand come or gone: fine mode is earned again. */
    fun reset() {
        on = false
        since = null
    }
}
