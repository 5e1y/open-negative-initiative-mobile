package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.DevelopStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import uniffi.oni_mobile_ffi.Displayed

/** What stands over the stage while a photo's first frame is awaited; `covers` those that hide the surface under them. */
enum class Phase(val covers: Boolean) {
    IDLE(false), HOLD(false), PLATE(true), STAND_IN(true), PLACEHOLDER(true), SURFACING(false)
}

/** The stage's phase for `photo`; while it surfaces, `left` is what the landed frame comes up through. */
data class Develop(val phase: Phase = Phase.IDLE, val photo: Int? = null, val left: Phase = Phase.IDLE)

/** A photo whose first frame is awaited: whether its `tile` can be laid, and whether a frame is `held` on the stage. */
data class Awaited(val photo: Int, val tile: Boolean, val held: Boolean)

/** Where the engine says `photo` will lie, read as it opens, before its first frame; none where it cannot say. */
data class Laid(val photo: Int, val at: Displayed?)

/** The phase of a wait `since` milliseconds old, the photo left held for `hold` of them. */
fun awaiting(since: Long, hold: Long, tile: Boolean): Phase = when {
    since < hold -> Phase.HOLD
    tile -> Phase.STAND_IN
    since < DevelopStyle.voidMs -> Phase.PLATE
    else -> Phase.PLACEHOLDER
}

/** Tells each phase as it begins, following `awaited`, none once the frame has landed, on the clock `now`. */
suspend fun develop(awaited: Flow<Awaited?>, now: () -> Long, tell: (Develop) -> Unit) {
    var shown = Develop()
    var photo: Int? = null
    var opened = 0L
    var hold = 0L
    fun say(next: Develop) {
        if (next != shown) {
            shown = next
            tell(next)
        }
    }
    awaited.collectLatest { wait ->
        if (wait == null) {
            photo = null
            if (shown.phase.covers) {
                say(Develop(Phase.SURFACING, shown.photo, shown.phase))
                delay(DevelopStyle.surfaceMs.toLong())
            }
            say(Develop())
            return@collectLatest
        }
        if (wait.photo != photo) {
            photo = wait.photo
            opened = now()
            // Nothing to hold where no frame lies, or where the stage is covered for a photo that never landed.
            hold = if (wait.held && !shown.phase.covers) DevelopStyle.holdMs else 0L
        }
        while (true) {
            val since = now() - opened
            say(Develop(awaiting(since, hold, wait.tile), wait.photo))
            val next = listOf(hold, DevelopStyle.voidMs).filter { it > since }.minOrNull() ?: break
            delay(next - since)
        }
    }
}
