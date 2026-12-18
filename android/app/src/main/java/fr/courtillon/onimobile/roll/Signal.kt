package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.DS
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** What the work signal is asked to say: no work, work under way, or work hidden while Before is held. */
enum class Work { NONE, UNDER_WAY, HIDDEN }

/**
 * The work signal as `asked` drives it, told to `show`: work under way `waitMs` shows it, and once shown it stays
 * `waitHeldMs` on `now`'s clock at least, so a short wait says nothing and a long one never flickers; Before drops it at once.
 */
suspend fun signal(asked: Flow<Work>, now: () -> Long, show: (Boolean) -> Unit) {
    var on = false
    var since = 0L
    asked.distinctUntilChanged().collectLatest { work ->
        when (work) {
            Work.UNDER_WAY -> if (!on) {
                delay(DS.Motion.waitMs)
                on = true
                since = now()
                show(true)
            }
            Work.HIDDEN -> if (on) {
                on = false
                show(false)
            }
            Work.NONE -> if (on) {
                delay((DS.Motion.waitHeldMs - (now() - since)).coerceAtLeast(0L))
                on = false
                show(false)
            }
        }
    }
}
