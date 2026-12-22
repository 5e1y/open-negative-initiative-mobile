package fr.courtillon.onimobile.ds

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import fr.courtillon.onimobile.R
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * How a pocket is cut, in `PocketStyle`'s units: its front's height, how much lower than the slit's rest its prints
 * stand (`sunk`), its flap's length when it closes with one, and where its canister's sticker is pressed.
 */
enum class PocketShape(
    val front: Float,
    val stickerAt: Offset,
    val stickerTall: Float = 78f,
    val sunk: Float = 0f,
    val flap: Float = 0f,
) {
    NOTCH(142f, Offset(296f, 78f)),
    TUCK(150f, Offset(296f, 98f), flap = 66f),
    ENVELOPE(156f, Offset(302f, 114f), 62f, sunk = 16f, flap = 124f),
    STRING(158f, Offset(296f, 104f), flap = 60f),
    WINDOW(172f, Offset(298f, 132f), 66f),
    CLEAR(176f, Offset(296f, 120f), sunk = 62f),
    TEAR(152f, Offset(296f, 102f), flap = 46f),
    TAB(148f, Offset(296f, 88f), sunk = -14f),
    BIAS(158f, Offset(296f, 112f), sunk = 14f),
    CUFF(154f, Offset(296f, 100f)),
    CASE(160f, Offset(294f, 104f)),
    STAMP(156f, Offset(290f, 92f), sunk = 4f),
    GUSSET(134f, Offset(296f, 82f), sunk = -26f),
    ;

    /** The room over the front its open fan and its raised flap stand in. */
    val room = maxOf(PocketStyle.room - minOf(sunk, 0f), flap + PocketStyle.flapAir)
    val tall = room + front + PocketStyle.foot

    companion object {
        val tallest = entries.maxOf { it.tall }
    }
}

/** What a pocket is made of: its own colour, bare, how much of it stands in the light's way, and its grain's tile. */
enum class PocketPaper(val bare: Color, @DrawableRes val grain: Int, val body: Float = 1f) {
    WOVE(Color(0xFFE9E4D8), R.drawable.paper_velin),
    KRAFT(Color(0xFFB78A5B), R.drawable.paper_kraft),
    RECYCLED(Color(0xFFD5CDBB), R.drawable.paper_recycle),
    LAID(Color(0xFFE6DCC3), R.drawable.paper_verge),
    COTTON(Color(0xFFE8E5DD), R.drawable.paper_coton),
    CANVAS(Color(0xFFCFC4AC), R.drawable.paper_toile),
    GREYBOARD(Color(0xFFA09787), R.drawable.paper_carton),
    GLASSINE(Color(0xFFF7ECD2), R.drawable.paper_cristal, body = 0.5f),
    TYVEK(Color(0xFFE4E5E4), R.drawable.paper_tyvek),
    CRUMPLED(Color(0xFFDDD6C6), R.drawable.paper_froisse),
    SATIN(Color(0xFFEBE9E4), R.drawable.paper_satin),
}

/** The pocket a roll wears: drawn at random once as the roll comes, then its own until it is changed by hand. */
@Immutable
data class PocketLook(val shape: PocketShape, val paper: PocketPaper) {
    fun text(): String = "${shape.name};${paper.name}"

    companion object {
        /** A pocket no roll wears yet: Home's empty space. */
        val PLAIN = PocketLook(PocketShape.NOTCH, PocketPaper.WOVE)

        /** A look as `text` keeps it, a colour kept after it by an older version left aside; null when its shape or paper is none this one cuts. */
        fun parse(text: String?): PocketLook? {
            val f = text?.split(';') ?: return null
            return PocketLook(
                PocketShape.entries.firstOrNull { it.name == f.getOrNull(0) } ?: return null,
                PocketPaper.entries.firstOrNull { it.name == f.getOrNull(1) } ?: return null,
            )
        }

        fun drawn(by: Random = Random): PocketLook = PocketLook(PocketShape.entries.random(by), PocketPaper.entries.random(by))

        /** A look drawn in place of `from`, last, and those that pass before it: along the shapes' own row, far enough to be seen. */
        fun drawn(from: PocketLook, by: Random = Random): List<PocketLook> {
            val n = PocketStudioStyle.passes
            val here = from.shape.ordinal
            val far = PocketShape.entries.filter { abs(it.ordinal - here) >= n }.random(by).ordinal - here
            return (1..n).map { PocketLook(PocketShape.entries[here + (far * it / n.toFloat()).roundToInt()], PocketPaper.entries.random(by)) }
        }
    }
}
