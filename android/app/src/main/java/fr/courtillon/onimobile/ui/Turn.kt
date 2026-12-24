package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import fr.courtillon.onimobile.ds.DS
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import uniffi.oni_mobile_ffi.Photo

/** A photo `aspect` wide for one high fitted whole and centred in `stage`, as the engine lays it at fit. */
fun fitted(aspect: Float, stage: Rect): Rect {
    val w = min(stage.width, stage.height * aspect)
    val h = w / aspect
    val c = stage.center
    return Rect(c.x - w / 2, c.y - h / 2, c.x + w / 2, c.y + h / 2)
}

/**
 * The print's scale at `degrees` of turn: `even` at a half turn, `odd` at a quarter, between them by sin², which is
 * exact at every quarter, so a burst through 180° and 270° never stretches it.
 */
fun scaleAt(degrees: Float, even: Float, odd: Float): Float {
    val s = sin(Math.toRadians(degrees.toDouble())).toFloat()
    return even + (odd - even) * s * s
}

/** How dark a print turned `degrees` over is: nothing face on, the most edge-on. */
fun shade(degrees: Float): Float = DS.TurnStyle.shade * abs(sin(Math.toRadians(degrees.toDouble())).toFloat())

/** How the engine lays the photo: its quarter turns, 0 to 3, as it counts them, and its mirror. */
data class TurnPose(val quarters: Int, val mirrored: Boolean) {
    /** Turned by `by` of the engine's quarters. */
    fun turned(by: Int): TurnPose = TurnPose(Math.floorMod(quarters + by, 4), mirrored)

    fun flipped(): TurnPose = TurnPose(quarters, !mirrored)

    /**
     * The engine's quarter that turns the photo clockwise on the screen: its turns run counter-clockwise as laid (the
     * desktop's Rotate sends three) and its mirror is laid after them, so once mirrored a turn reads the other way.
     */
    val clockwise: Int get() = if (mirrored) 1 else -1

    /** Where the scan's place `at`, a share of it across and down, lies on the photo laid so; its crop and angle left out. */
    fun laid(at: Offset): Offset {
        var p = at
        repeat(quarters) { p = Offset(p.y, 1f - p.x) }
        return if (mirrored) Offset(1f - p.x, p.y) else p
    }

    /** The scan's place under `at` on the photo laid so. */
    fun scanned(at: Offset): Offset {
        var p = if (mirrored) Offset(1f - at.x, at.y) else at
        repeat(quarters) { p = Offset(1f - p.y, p.x) }
        return p
    }
}

/** How photo `this` is laid, as its settings hold it. */
internal fun Photo.pose() = TurnPose(quarterTurns.toInt(), mirrored)
