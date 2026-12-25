package fr.courtillon.onimobile.ds

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlin.math.PI

/** The photo's view under two fingers: how far it gives, when a flick glides on, the spring that brings it back. */
object ZoomStyle {
    /** How far a pan follows the hand past the photo's edge. */
    val reach = 48.dp
    /** A flick glides on from this far a second, slowed by `friction`, and is at rest under `flingRest` a second. */
    val flingFrom = 400.dp
    val flingRest = 16.dp
    const val friction = 1.5f
    /** REVEAL, the view's own spring, critically damped. */
    const val revealDamping = DS.Motion.chromeDamping
    val revealStiffness = stiffness(0.2f)
    /** The longest a double tap waits for the picture it ends on before the view sets off. */
    const val leadMs = 50L
    /** Two scales this close, as a logarithm, are one: the way from view to view is a pan. */
    const val alike = 0.05
    /** Where a view's spring is at rest: this share of its scale, this much of a pixel. */
    const val restScale = 0.001f
    const val restPixels = 0.5f

    /** A spring's stiffness from the time it answers in, as the desktop's motion tokens give it. */
    internal fun stiffness(response: Float): Float = (2 * PI / response).let { it * it }.toFloat()
}

/** Where a tag sits on the print, when two crowd it, and how one comes. */
object TagSeat {
    /** Inside the photo's corner, by this much each way. */
    val inset = 12.dp
    /** What is seen of the photo narrower than this holds one tag alone. */
    val crowd = 180.dp
    /** The Caption role, its figures of one width. */
    val text: TextStyle
        @Composable get() = textStyle(TextRole.CAPTION, Tone.INK).copy(fontFeatureSettings = DS.Type.figures)
}
