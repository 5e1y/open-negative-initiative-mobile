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
    /** The light the film runs through, this share of its way: a negative before it, its photo after. */
    const val gateAt = 0.5f
    val gate = 2.dp
    val gateGlow = 14.dp
    const val gateGlowAlpha = 0.34f

    /** The developing tank: its side, and one hand's turn and back. */
    val tank = 112.dp
    val tankSmall = 72.dp
    const val tankMs = 3000
    /** Its liquid: the film's own amber, this much of the tank filled, and how far it slops, in degrees. */
    val developer = DS.Colour.filmInk
    const val developerAlpha = 0.82f
    const val filled = 0.7f
    const val slop = 15f

    /** The drying line: its room, its prints' longest side, their pitch, the wire's sag, the peg. */
    val line = 168.dp
    val print = 120.dp
    val printPitch = 140.dp
    val sag = 10.dp
    val wireTop = 14.dp
    val wire = 1.dp
    val pegWidth = 6.dp
    val pegHeight = 16.dp
    val pegOver = 5.dp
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
