package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

/**
 * The contact sheet as the engine prints it (`oni_engine::contact`): its lengths in the file's own pixels, its inks a
 * film's edge print on black paper. The file is the reference: a length or an ink moves there first.
 */
object PrintedStyle {
    const val columns = 5
    const val tile = 1024f
    const val gap = 30f
    const val margin = 60f
    const val apart = 120f
    const val foot = 240f
    const val band = 270f
    const val number = 56f
    const val SIGNATURE = "#madewithoni"

    val paper = Color.Black
    private val numbers = TextStyle(color = Color(0xFFCBA372), fontFamily = DS.Type.family, fontWeight = FontWeight.Bold)
    val signature = TextStyle(color = Color.White, fontFamily = DS.Type.displayFamily, fontWeight = FontWeight.Black, fontSize = 40.sp)
    /** A number `tall` pixels high, whatever the phone's size of words: it is a picture of the file. */
    fun numbers(tall: Float, density: Density) = numbers.copy(fontSize = with(density) { tall.toSp() })
    /** The signature at the size that spans `wide` pixels, `measured` pixels at its own. */
    fun signature(wide: Float, measured: Int) = signature.copy(fontSize = signature.fontSize * (wide / measured))
    /** The paper's edge, lit: black on the ground, it would not show. */
    val edge = DS.Colour.hairline

    /** The roll's photos gather on the paper, or leave it, in this many seconds. */
    const val gathers = 0.7f
    /** The paper is there before the photos have landed on it: whole at this share of their way. */
    const val laid = 0.6f
    /** A photo printed comes to its full light in this long, the next one this long after it at the soonest. */
    const val prints = 0.45f
    const val turn = 0.05f
}
