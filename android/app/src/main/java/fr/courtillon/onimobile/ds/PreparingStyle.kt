package fr.courtillon.onimobile.ds

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Preparing's film and its pace: the tokens `DS.FilmStyle` does not hold. */
object PreparingStyle {
    /** The least time between two readings of the progress aloud. */
    const val countSayMs = 10_000L
    /** The frames measured before the finish is said, and the progress poll's pace on screen. */
    const val etaAfter = 3
    const val pollMs = 150L
    /** Under the film: the progress, the caption on leaving under it. */
    val progressTop = DS.Rhythm.content
    val leaveTop = DS.Rhythm.sectionBelow
    /** The film as large as its room: the frame measured across all but this each side, where its neighbours peek. */
    val peek = DS.Space.xxl
    /** On its side, the film's ends melt over this, inside the neighbours' peek so the frame measured is never dimmed. */
    val sideFade = DS.Space.l

    /** The film's rails. Under the frame: a gap, the hole row, a gap, the edge print's band, a margin. */
    val railTop = 14.dp
    val railHoleDrop = 3.dp
    val printGap = 2.dp
    val printBand = 9.dp
    val printMargin = 2.dp
    val railBottom = railHoleDrop + DS.FilmStyle.holeHeight + printGap + printBand + printMargin
    /** The edge print: its face, the face's cap height in ems, where its two words are centred. */
    val printSize = 10.sp
    val printTracking = 0.04.em
    const val printCap = 0.714f
    const val printFirst = 0.25f
    const val printSecond = 0.75f
    /** A word printed once, the flat-field frame's, is centred on its frame so it never runs past it. */
    const val printOnly = 0.5f
    val print = TextStyle(color = DS.FilmStyle.print, fontFamily = DS.Type.family, fontWeight = FontWeight.Medium, fontSize = printSize, letterSpacing = printTracking, fontFeatureSettings = "tnum")
    /** The edge print at the film's scale on this screen. */
    fun printAt(scale: Float): TextStyle = print.copy(fontSize = printSize * scale)
    /** The arrow before a frame's number. */
    val arrowWidth = 4.dp
    val arrowHeight = 5.dp
    val arrowGap = 2.dp
}
