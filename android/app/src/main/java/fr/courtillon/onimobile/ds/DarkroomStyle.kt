package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The waits' one world, the darkroom (owner, 2026-12-22): each wait is the lab's own gesture for the work under way, drawn
 * on the roll's own photos. Everything is a function of one or two shares read as it draws: no asset, nothing recomposed.
 */
object DarkroomStyle {
    /** The bath's front, crossing a picture: the light it pushes ahead of it, its crest's stroke, its waves. */
    const val bathMs = 460
    const val bathLight = 0.3f
    const val bathAlpha = 0.2f
    const val crestAlpha = 0.75f
    val crest = 1.5.dp
    /** The waves' height as a share of the picture's width, how many stand along the front, how far they run in a pass. */
    const val waveHeight = 0.022f
    const val waves = 1.6f
    const val waveRun = 1.25f
    /** The front is laid as this many straight steps, too short to be seen as such. */
    const val waveSteps = 28
    /** A print still to come, as paper in the developer: its lights first, its contrast this much too high at the start. */
    const val developMs = 420
    const val harsh = 2.4f
    const val dim = 1.25f

    /** The roll's photos drawn across the screen as one band: its height, a photo's width as a share of it. */
    val film = 72.dp
    const val framePitch = 1.5f
    /** A negative on the light table: a colour film's orange base and its densest, a black and white one's. */
    val mask = Color(0xFFE9A06A)
    val maskDense = Color(0xFF4A2A2E)
    val greyBase = Color(0xFFC9C9C9)
    val greyDense = Color(0xFF1E1E1E)
    /** The light the film runs through, this share of its way: a negative before it, its photo after. */
    const val gateAt = 0.5f
    val gate = 2.dp
    val gateGlow = 14.dp
    const val gateGlowAlpha = 0.34f

    /** The blank sheet afloat in the developer: its box's side, a round of its sway, how it lies and sways in degrees. */
    val sheet = 176.dp
    val sheetSmall = 144.dp
    const val floatMs = 5200
    const val paperLean = -3f
    const val sway = 1.6f
    /** Paper under water, never quite white, so the light on the rings is brighter than it. */
    val paperLit = Color(0xFFDAD5CB)
    val paper = Color(0xFFC9C3B7)
    val paperDeep = Color(0xFFAEA79A)
    /** Each drop's place from the middle, in shares of the box, and when it falls in the round; how much of the round it rings for. */
    val drops = listOf(Triple(-0.17f, -0.08f, 0.02f), Triple(0.2f, 0.09f, 0.36f), Triple(-0.02f, 0.14f, 0.68f))
    const val dropLife = 0.5f
    /** Its rings: how many, the gap from one to the next, what each keeps of the last's light, how far they run, how flat they lie, their stroke. */
    const val ringsEach = 3
    const val ringGap = 0.13f
    const val ringLess = 0.6f
    const val ringReach = 0.62f
    const val ringFlat = 0.6f
    const val ringWide = 0.009f
    /** Their light off the sheet, on the dark water, and the shade each throws on the sheet. */
    const val ringOnWater = 0.14f
    const val ringShade = 0.28f

    /** The drying line: its room, its prints' longest side, their pitch, the wire's sag, the peg. */
    val line = 212.dp
    val print = 164.dp
    val printPitch = 184.dp
    val sag = 10.dp
    val wireTop = 14.dp
    val wire = 1.dp
    val pegWidth = 7.dp
    val pegHeight = 22.dp
    val pegOver = 6.dp
    /** The peg's wood, its shaded side, its spring; the light a print catches as it swings, and its shade on the wall. */
    val wood = Color(0xFFD9B98A)
    val woodDeep = Color(0xFFA9824F)
    val spring = Color(0xFF8C8C8C)
    const val sheen = 0.22f
    const val hungShade = 0.35f
    /** How far a print swings as the line is drawn along, in degrees a pitch of lag, never past `swingMost`. */
    const val swing = 26f
    const val swingMost = 16f
    const val swingDamping = 0.22f
    const val swingStiffness = 90f

    /** The safelight over a wait that fills the screen, out before a photo is judged. */
    val safelight = Color(0xFFC2341D)
    const val safelightAlpha = 0.2f
    const val safelightReach = 0.95f
}

/**
 * The app's opening: the desktop's mark drawn in by the system's splash (`splash_mark.xml`), then opened over the first
 * screen. The first screen is ready under it meanwhile; the mark is let finish, never waited for past `mostMs`.
 */
object OpeningStyle {
    const val mostMs = 600L
    const val outMs = 260L
    /** The mark grows to this as it goes, as an iris opened on what lies under it. */
    const val grow = 1.7f
}
