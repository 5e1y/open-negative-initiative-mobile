package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.DevelopStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import uniffi.oni_mobile_ffi.Displayed

/**
 * What stands over the stage while a photo's first frame is awaited; `covers` those that hide the surface under them:
 * the photo left held, the bare canvas, the photo's own preview, then that preview dissolving over the frame landed.
 */
enum class DevelopPhase(val covers: Boolean) {
    IDLE(false), HOLD(false), PLATE(true), PREVIEW(true), SURFACING(false)
}

/** The stage's phase for `photo`; while it surfaces, `left` is what the landed frame comes up through. */
data class Develop(val phase: DevelopPhase = DevelopPhase.IDLE, val photo: Int? = null, val left: DevelopPhase = DevelopPhase.IDLE)

/** A photo whose first frame is awaited: whether its `preview` can be laid, and whether a frame is `held` on the stage. */
data class Awaited(val photo: Int, val preview: Boolean, val held: Boolean)

/** Where the engine says `photo` will lie, read as it opens, before its first frame; none where it cannot say. */
data class Laid(val photo: Int, val at: Displayed?)

/** The phase of a wait `since` milliseconds old: the preview at once, else the photo left held for `hold` of them. */
fun awaiting(since: Long, hold: Long, preview: Boolean): DevelopPhase = when {
    preview -> DevelopPhase.PREVIEW
    since < hold -> DevelopPhase.HOLD
    else -> DevelopPhase.PLATE
}

/** How long what stood over the stage takes to leave: a preview dissolves, the bare canvas goes behind the bath. */
fun leavesMs(left: DevelopPhase): Int = if (left == DevelopPhase.PLATE) DevelopStyle.bathMs else DevelopStyle.surfaceMs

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
                say(Develop(DevelopPhase.SURFACING, shown.photo, shown.phase))
                delay(leavesMs(shown.left).toLong())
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
        // Time slept counts too: a clock that stands still (a test's) still reaches each phase.
        var slept = 0L
        while (true) {
            val since = maxOf(now() - opened, slept)
            say(Develop(awaiting(since, hold, wait.preview), wait.photo))
            val next = hold.takeIf { it > since && !wait.preview } ?: break
            delay(next - since)
            slept = next
        }
    }
}
