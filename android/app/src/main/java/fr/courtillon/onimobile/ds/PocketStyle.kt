package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color

/**
 * A roll as a photo lab's pocket, its prints fanned out of it. Every length is in units of a pocket `wide` across, so a
 * narrower pocket is the same one smaller; angles are in degrees.
 */
object PocketStyle {
    const val wide = 362f
    /** The room the pocket and its open fan stand in, the pocket at its foot. */
    const val tall = 238f

    /** The pocket: its back a step higher than its front, the thumb's notch in the front's edge, the stripe along its foot. */
    const val back = 134f
    const val front = 112f
    const val backCorner = 14f
    const val frontCorner = 12f
    const val footCorner = 26f
    const val notch = 27f
    const val notchRise = 3f
    const val stripe = 11f
    /** The pocket's inside, its colour under this much black. */
    const val inside = 0.4f

    /** The most prints a pocket shows, and one's size, border and corner. */
    const val prints = 5
    const val printWide = 150f
    const val printTall = 100f
    const val printBorder = 3f
    const val printCorner = 7f
    /** How far over the front's edge an open print stands, and how much lower a closed one lies. */
    const val out = 84f
    const val sunk = 66f
    /** The fan turns about a point this far under the prints, by this much from one to the next, closed then open. */
    const val pivot = 340f
    const val shut = 3.5f
    const val spread = 8.2f
    /** A print lifted under the finger: how high, how much larger, how much of its lean it keeps. */
    const val liftRise = 34f
    const val liftGrow = 0.22f
    const val liftLean = 0.3f

    /** The name and its count: their inset, the last line's foot, the air kept before the canister, their gap. */
    const val nameLeft = 18f
    const val nameFoot = 24f
    const val nameRoom = 268f
    const val nameSize = 34f
    const val nameLine = 38f
    const val nameTracking = -0.045f
    const val countSize = 14f
    const val countGap = 5f
    const val countDrop = 4f
    const val countAlpha = 0.75f
    /** A long name shrinks to `nameOne` of its size on one line, then to `nameLeast` on two, before it is cut. */
    const val nameOne = 0.68f
    const val nameLeast = 0.42f
    const val nameLines = 2
    const val nameStep = 0.04f

    /** The canister, a sticker cut out with a white edge: its art's box, its lean closed then open. */
    const val stickerWide = 44f
    const val stickerTall = 74f
    const val stickerRight = 12f
    const val stickerFoot = 26f
    const val stickerEdge = 2.5f
    const val stickerDrop = 2f
    const val stickerBlur = 3f
    const val stickerShut = -3f
    const val stickerOpen = 9f
    /** The share of its size it is first pressed on from. */
    const val stickerFrom = 0.6f

    /**
     * The prints lean together with the scroll, this many degrees at most, by so much for each dp a second of its speed,
     * and settle on a spring that never passes its place: a looser one read as random (owner, 2026-12-22).
     */
    const val swayMost = 1.6f
    const val swayTake = 0.00083f
    const val swayStiffness = 150f
    const val swayDamping = 1f

    /** A pocket opens as this point of it nears `near` of the screen's height: whole within `plateau`, shut past `fall` more. */
    const val eye = 120f
    const val near = 0.42f
    const val plateau = 0.17f
    const val fall = 0.34f
    /** On its side the row opens about its middle. */
    const val nearAcross = 0.5f
    const val plateauAcross = 0.3f
    const val fallAcross = 0.3f
    /** The first time a pocket is seen it opens over `enterMs`, each `enterLagMs` after the one before. */
    const val enterMs = 560
    const val enterLagMs = 70

    /** The share of the pocket's width, about its middle, a finger slides across its prints on. */
    const val slide = 0.8f

    val paper = Color(0xFFFBFAF6)
    val blank = DS.Colour.control
    val stickerShadow = DS.Colour.black.copy(alpha = 0.47f)

    /** The label's inks, and what a pocket whose canister is not drawn yet is made of. */
    val inkLight = DS.Colour.white
    val inkDark = Color(0xFF17130F)
    val plain = PocketColours(DS.Colour.surface, DS.Colour.ink, DS.Colour.control)
}
