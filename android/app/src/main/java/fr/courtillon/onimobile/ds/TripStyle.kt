package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

/** A print's way between its pocket and its place on a screen, there and back. Times are in seconds, angles in degrees. */
object TripStyle {
    /** The print slides flat along its own axis until its foot clears the pocket's edge by `clear` units, then flies. */
    const val slide = 0.27f
    const val fly = 0.82f
    const val clear = 10f
    /** The speed it leaves at, at least, and how high over its place it comes from. */
    val leaves = 300.dp
    val lands = 6.dp
    /** In the air it bends as a sheet does, tips back, turns toward its side, and comes nearer the eye. */
    const val bend = 38f
    const val tips = -22f
    const val turns = 20f
    const val rolls = -6f
    const val nears = 0.07f
    /** It is drawn in this many bands while it bends, each this many units over the next so no seam shows. */
    const val bands = 6
    const val under = 0.7f
    /** It takes the shape of its place between these shares of its flight. */
    const val shapes = 0.25f
    const val shaped = 0.9f

    /** Behind the fan the prints still to come wait lower, by so much each, down to this. */
    const val waits = 42f
    const val waitsMost = 90f
    /** How many prints deep a pocket is drawn; one deep in it comes up to a slot let go at this pace. */
    const val deep = 7f
    const val steps = 14f

    /** The pocket gives a little at each print: how far, how fast it dies out, how fast it swings. */
    val knock = 1.dp
    const val knockFades = 7f
    const val knockSwings = 15f

    /** The one light that slides over a sheet in the air: very wide, and never darker than the sheet. */
    val sheen = Brush.verticalGradient(0f to DS.Colour.white.copy(alpha = 0f), 0.45f to DS.Colour.white.copy(alpha = 0.14f), 1f to DS.Colour.white.copy(alpha = 0f))
}
