package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** The held look's key over the tools: a compact disc of the photo it was copied from, its way into it, and its disc over the grid. */
object LookStyle {
    val disc = DS.ButtonStyle.compact
    val ring = DS.Stroke.emphasis
    val glyph = DS.ButtonStyle.icon
    /** The picture left on the photo it came from, where the key lets the look go. */
    const val own = 0.35f
    /** The photo going into its key: how long, and the last stretch of the way it fades over. */
    const val flyMs = 360
    const val fadeOver = 0.15f
    /** The disc at the grid's foot, its air under it, and how much it grows in the hand. */
    val bubble = 64.dp
    val bubbleFoot = DS.Space.m
    const val bubbleGrows = 0.1f
    /** In the hand it stands this high over the finger; pulled this far down, it is let go. */
    val bubbleLift = 44.dp
    val bubbleDrop = 40.dp
    /** The air to its second ring while each photo tapped takes the look. */
    val armedAir = DS.Space.xs
    /** A photo passed gives by this share of its tile; the finger's way is read this many times a tile. */
    const val tileGives = 0.1f
    const val sampled = 3f
}
