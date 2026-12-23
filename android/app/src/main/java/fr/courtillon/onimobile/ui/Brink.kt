package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import uniffi.oni_mobile_ffi.Displayed

/** How far a zoomed photo still goes with the finger before its edge meets the stage's, to the right and to the left. */
internal data class Slack(val right: Float, val left: Float)

internal fun Displayed.slack() = Slack(
    max(0f, (stage.left - photo.left).toFloat()),
    max(0f, (photo.right - stage.right).toFloat()),
)

/**
 * A zoomed photo under one finger: it pans to its own edge, and the run that edge refuses turns to the next photo. A fling
 * that only meets the edge turns nothing; one begun there does (`from`, where the photo stood as the finger came down).
 */
internal class Brink(private val pager: Pager, private val slop: Float, private val from: Slack) {
    /** The run refused so far, its sign the finger's way, the run down meanwhile, and what the pager was told of it. */
    private var refused = 0f
    private var down = 0f
    private var told = 0f

    val atEdge = from.left < slop || from.right < slop

    /** Whether the finger moves the photos rather than the view. */
    var paging = false
        private set

    /** The finger moved by `pan` with `slack` left to the photo: what of it the photo itself takes. */
    fun push(pan: Offset, slack: Slack): Offset {
        val back = if (refused != 0f && sign(pan.x) == -sign(refused)) sign(pan.x) * minOf(abs(pan.x), abs(refused)) else 0f
        refused += back
        val left = pan.x - back
        val goes = if (refused != 0f) 0f else left.coerceIn(-slack.left, slack.right)
        val over = left - goes
        // Past the roll's end there is no photo to turn to: the view gives like rubber.
        if (over != 0f && !pager.leads(next = over < 0f)) return pan
        refused += over
        down = if (refused == 0f) 0f else down + abs(pan.y)
        val run = sign(refused) * max(0f, abs(refused) - slop)
        if (!paging && run != 0f && abs(refused) >= down) {
            pager.prime()
            pager.begin()
            paging = true
        }
        if (!paging) return Offset(goes, pan.y)
        if (run == 0f) {
            release(0f)
            return Offset(goes, pan.y)
        }
        pager.drag(run - told)
        told = run
        return Offset(goes, 0f)
    }

    /** The finger lifted at `speed` along: the next photo past its share of the way, or flung from the edge itself. */
    fun release(speed: Float) {
        if (paging) pager.release(speed, flings = (if (refused < 0f) from.left else from.right) < slop)
        paging = false
        refused = 0f
        down = 0f
        told = 0f
    }
}
