package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * A roll as a photo lab's pocket, its prints fanned out of it. Every length is in units of a pocket `wide` across, so a
 * narrower pocket is the same one smaller; angles are in degrees.
 */
object PocketStyle {
    const val wide = 370f
    /** The paper itself, its shadow's air kept either side: a pocket never fills its place from edge to edge. */
    const val across = 342f
    /** The room over a front its open fan stands in, a raised flap's air over its tip, and the shadow's under the foot. */
    const val room = 106f
    const val flapAir = 6f
    const val foot = 12f

    /** The most prints a pocket shows, and one's size, border and corner. */
    const val prints = 5
    const val printWide = 148f
    const val printTall = 99f
    const val printBorder = 4f
    const val printCorner = 2f
    /** How far over the front's edge an open print stands, and how much lower a closed one lies. */
    const val out = 81.5f
    const val sunk = 46f
    /** The fan turns about a point this far under the prints, by this much from one to the next, closed then open. */
    const val pivot = 340f
    const val shut = 3f
    const val spread = 6.7f
    /** A print lifted under the finger: how high, how much larger, how much of its lean it keeps. */
    const val liftRise = 26f
    const val liftGrow = 0.16f
    const val liftLean = 0.3f

    /** The eye stands this far off, and looks at the front this share of its height down, a little from above. */
    const val eyeFar = 1300f
    const val eyeDown = 0.3f
    const val rest = -7f
    /** How much a pocket leans with its place on Home, from the middle to the edge. */
    const val restReach = 15f
    /** The front turns about its foot, its mouth open by so many degrees: its fan shut, open, then the pocket closed. */
    const val mouthShut = 3.4f
    const val mouthOpen = 4.6f
    const val mouthClosed = 1.5f
    /** Closing, by its share: the prints sink, the flap comes over, its tip `flapLag` degrees behind, then the tie. */
    const val sinkBy = 0.5f
    const val flapFrom = 0.36f
    const val flapBy = 0.88f
    const val flapLag = 78f
    const val tieFrom = 0.86f
    /** A flap at rest leans back this much, bends this much, and is drawn in this many bands. */
    const val flapRest = -9f
    const val flapBend = 1.3f
    const val flapBands = 8
    /** Closing with a flap, then without one. */
    const val foldMs = 1050
    const val sinkMs = 560
    /** Turned by the finger: degrees for each unit, and the most it turns across and up. */
    const val turnTake = 0.3f
    const val turnMost = 38f
    const val riseTake = 0.25f
    const val riseMost = 26f

    /** The name and its count, as shares of the name's size but the gap: the count's size, its air. */
    const val nameSize = 32f
    const val nameLine = 1.12f
    const val nameTracking = -0.045f
    const val countSize = 0.42f
    const val countGap = 5f
    const val countAlpha = 0.8f
    /** A long name shrinks to `nameOne` of its size on one line, then to `nameLeast` on two, before it is cut. */
    const val nameOne = 0.68f
    const val nameLeast = 0.42f
    const val nameLines = 2
    const val nameStep = 0.04f

    /** The canister, a sticker cut out with a white edge: its art's height, its lean. */
    const val stickerTall = 78f
    const val stickerEdge = 3f
    const val stickerDrop = 1.1f
    const val stickerBlur = 1.8f
    const val stickerLean = 8f
    /** The share of its size it is first pressed on from. */
    const val stickerFrom = 0.6f

    /** The grain's tile, this many units a side. */
    const val grain = 256f
    /** The sheets are made this much finer than the screen, so one turned by the eye stays sharp. */
    const val finer = 1.2f
    /** A draft's share of a pocket's pixels a side: half, the least a picture may be shown on while it moves. */
    const val draft = 0.5f
    /** Ahead of a scroll: so many pockets made whole, then drafts of so many more, what the memory holds together. */
    const val aheadWhole = 4
    const val aheadDrafts = 24
    /** The air round a sheet's image its shadow falls in, and what stands over the front's edge on it. */
    const val air = 16f
    const val over = 56f
    val window = Rect(18f, 18f, across - 18f, 102f)
    val upperWasher = Offset(across / 2, 42f)
    val lowerWasher = Offset(across / 2, 86f)

    /**
     * The prints lean together with the scroll, this many degrees at most, by so much for each dp a second of its speed,
     * and settle on a spring that never passes its place: a looser one read as random (owner, 2026-12-22).
     */
    const val swayMost = 1.6f
    const val swayTake = 0.00083f
    const val swayStiffness = 150f
    const val swayDamping = 1f

    /** A pocket opens as its middle nears `near` of the screen's height: whole within `plateau`, shut past `fall` more. */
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

    /** Waited on, its fan opens and closes this much, this slowly, in seconds. */
    const val breathes = 0.72f
    const val breath = 2.4f

    /** The share of the pocket's width, about its middle, a finger slides across its prints on. */
    const val slide = 0.8f

    val paper = Color(0xFFF4F2EC)
    val blank = Color(0xFFDDDAD2)
    val stickerShadow = DS.Colour.black.copy(alpha = 0.5f)

    /** The label's inks, what a pocket whose canister is not drawn yet is made of, and a black pocket. */
    val inkLight = DS.Colour.white
    val inkDark = Color(0xFF1D1916)
    val plain = PocketColours(DS.Colour.surface, DS.Colour.ink, DS.Colour.control)
    /** The pocket's inside, its colour under this much black. */
    const val inside = 0.42f
    /** Lighter than this a film's colour is lost on a label. */
    const val pale = 0.68f
    const val legible = 3f

    /** The case's board, the labels stuck on, an eyelet's brass, the string. */
    val board = Color(0xFF9A9184)
    val plate = Color(0xFFEBE6D8)
    val brass = listOf(Color(0xFFFFF6D8), Color(0xFFC79A4B), Color(0xFF6D4B1B))
    val string = Color(0xFFF4ECD8)
    const val stringShare = 0.72f
    const val stringWide = 1.7f
    /** The string loose from the lower washer, then wound in an eight round both. */
    const val stringLoose = "M179 90C192 97 199 90 205 98S214 107 222 101"
    const val stringWound = "M171 96C158 96 160 80 171 72S184 50 182 41S160 33 160 42S184 66 183 85S160 99 159 86S183 60 181 41S161 32 161 44S180 70 190 92"

    /** The light on a print's gloss, never its dark side: over a photo that read as a shadow gone wrong (owner, 2026-12-22). */
    val gloss = Brush.linearGradient(
        0f to Color(0x1FFFFFFF), 0.38f to Color(0x00FFFFFF),
        start = Offset(0f, -10f), end = Offset(printWide, printTall + 10f),
    )
    /** The shade a flap throws on the front as it comes over it. */
    val fallShade = listOf(Color(0xCC000000), Color(0x88000000), Color(0x00000000))
    const val fallShadeMost = 0.6f
}
