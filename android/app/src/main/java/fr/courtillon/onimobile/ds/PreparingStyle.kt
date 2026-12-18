package fr.courtillon.onimobile.ds

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Preparing's film and its pace: the tokens `DS.FilmStyle` does not hold. */
object PreparingStyle {
    /** The least time between two ticks of photos landing, and between two readings of the progress aloud. */
    const val tickGapMs = 250L
    const val countSayMs = 10_000L
    /** Under the frame: the progress, the film under it, the caption on leaving under that. */
    val progressTop = DS.Rhythm.content
    val stripTop = DS.Rhythm.keyFoot
    val leaveTop = DS.Rhythm.sectionBelow

    /** The film's rails. Under the frame: a gap, the hole row, a gap, the edge print's band, a margin. */
    val railTop = 14.dp
    val railHoleDrop = 3.dp
    val printGap = 2.dp
    val printBand = 7.dp
    val printMargin = 2.dp
    val railBottom = railHoleDrop + DS.FilmStyle.holeHeight + printGap + printBand + printMargin
    /** The edge print: its face, the face's cap height in ems, where its two words are centred. */
    val printSize = 8.sp
    val printTracking = 0.04.em
    const val printCap = 0.714f
    const val printFirst = 0.25f
    /** The finale's key: Stop's words gone by `wordsOut` of its turn to blue, Open's in over `wordsIn` to `wordsInEnd`, crossing faint. */
    const val wordsOut = 0.40f
    const val wordsIn = 0.35f
    const val wordsInEnd = 0.75f
    const val printSecond = 0.75f
    val print = TextStyle(color = DS.FilmStyle.print, fontFamily = DS.Type.family, fontWeight = FontWeight.Medium, fontSize = printSize, letterSpacing = printTracking, fontFeatureSettings = "tnum")
    /** The arrow before a frame's number. */
    val arrowWidth = 4.dp
    val arrowHeight = 5.dp
    val arrowGap = 2.dp
}
