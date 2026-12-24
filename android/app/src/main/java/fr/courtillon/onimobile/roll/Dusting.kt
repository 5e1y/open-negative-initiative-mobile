package fr.courtillon.onimobile.roll

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.Dust
import uniffi.oni_mobile_ffi.Window

/**
 * What a hand asked of the dust, held on the photo until it is healed under it: a finger's places `points`, in fractions
 * of the photo, under a brush `brush` of its width in radius, and the `rings` it takes off.
 */
@Stable
class Healing(val points: List<Offset>, val brush: Float) {
    var rings by mutableStateOf<List<Window>>(emptyList())
        internal set
    /** Whether the photo is healed under it: it goes. */
    var done by mutableStateOf(false)
        internal set
}

/**
 * The open photo's dust while its tool is `up`: what the engine finds and what is corrected, a tap, a stroke or all of
 * it at once healing it. `open` names the photo, `ask` runs on its engine, `edit` as one undo step.
 */
@Stable
class Dusting internal constructor(
    private val scope: CoroutineScope,
    private val open: () -> Int?,
    private val work: CoroutineDispatcher,
    private val ask: suspend (CoroutineDispatcher, (Core) -> Dust?) -> Dust?,
    private val edit: ((Core) -> Unit) -> Job,
) {
    var up by mutableStateOf(false)
        private set
    /** The photo's dust as last read; none before, nor `found` in it until the photo is searched. */
    var dust by mutableStateOf<Dust?>(null)
        internal set
    /** What is asked and not yet healed, the last one still under the finger among them. */
    val healing = mutableStateListOf<Healing>()
    private var on: Int? = null
    private var search: Job? = null

    /** What is still there to take away, and what the photo no longer shows. */
    val found: Int get() = dust?.found?.size ?: 0
    val laid: Int get() = dust?.laid?.size ?: 0

    /** The tool taken up on the open photo, which is searched behind the hand. */
    fun start() {
        val here = open()
        if (here != on) clear()
        on = here
        up = true
        search?.cancel()
        search = scope.launch {
            read()
            if (dust?.found != null) return@launch
            ask(Dispatchers.IO) { it.findDust() }
            read()
        }
    }

    fun stop() {
        up = false
        search?.cancel()
        clear()
        on = null
    }

    private fun clear() {
        dust = null
        healing.clear()
    }

    /** The photo edited, by the hand here or an undo: its dust is read again. */
    internal suspend fun read() {
        val here = on ?: return
        val now = ask(work) { it.dust() }
        if (now != null && up && on == here && open() == here) dust = now
    }

    /** A finger's place, or its stroke so far, shown at once. */
    fun lay(h: Healing) {
        healing += h
    }

    /** `h` off the photo: healed and gone, or a stroke that ends in a swipe or a pinch. */
    fun drop(h: Healing) {
        healing -= h
    }

    /** The defect under a tap within `reach` taken away, or a corrected place given back, which `restored` is told. */
    fun touch(h: Healing, reach: Float, restored: () -> Unit) {
        val at = h.points.first()
        var back = false
        heal(h, { back = it.touchDust(at.x.toDouble(), at.y.toDouble(), reach.toDouble(), h.brush.toDouble()).restored }) { if (back) restored() }
    }

    /** What lies under the finger's stroke healed. */
    fun paint(h: Healing) {
        val points = h.points.flatMap { listOf(it.x.toDouble(), it.y.toDouble()) }
        heal(h, { it.paintDust(points, h.brush.toDouble()) })
    }

    /** Every defect found taken away, one undo step. */
    fun clean() = Healing(emptyList(), 0f).let { h ->
        lay(h)
        heal(h, { it.removeDust() })
    }

    private fun heal(h: Healing, f: (Core) -> Unit, landed: () -> Unit = {}) = scope.launch {
        // The rings it takes stay until the photo is healed under them.
        h.rings = dust?.found.orEmpty()
        edit(f).join()
        h.rings -= dust?.found.orEmpty().toSet()
        landed()
        ask(Dispatchers.IO) { it.awaitHealed(); null }
        h.done = true
    }
}
