package fr.courtillon.onimobile.ds

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

/** A pocket's colours, its film's own: its face, the ink printed on it, the stripe along its foot. */
@Immutable
data class PocketColours(val face: Color, val ink: Color, val stripe: Color)

/** A colour of a label and how many of its pixels are it. */
private class Tint(val share: Int, val r: Int, val g: Int, val b: Int) {
    val vivid = max(r, max(g, b)) - min(r, min(g, b))
    fun far(o: Tint): Int = (r - o.r).let { it * it } + (g - o.g).let { it * it } + (b - o.b).let { it * it }
}

/**
 * The colours of a canister drawn in `pixels` (ARGB, a square `side` wide): the one its label holds most of, a vivid one
 * before a grey, then the next that stands apart from it. Read off the art, so a person's own film has its pocket too.
 */
fun pocketColours(pixels: IntArray, side: Int): PocketColours {
    val s = PocketReading
    val step = max(1, side / s.across)
    // The label's middle alone: the canister's caps are black on every film, its sides in shade.
    val bins = HashMap<Int, IntArray>()
    var all = 0
    for (y in (side * s.top).toInt() until (side * s.bottom).toInt() step step) for (x in (side * s.left).toInt() until (side * s.right).toInt() step step) {
        val p = pixels[y * side + x]
        val (r, g, b) = Triple(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF)
        val bin = bins.getOrPut((r shr s.bits shl 16) or (g shr s.bits shl 8) or (b shr s.bits)) { IntArray(4) }
        bin[0]++
        bin[1] += r
        bin[2] += g
        bin[3] += b
        all++
    }
    val tints = bins.values.map { Tint(it[0], it[1] / it[0], it[2] / it[0], it[3] / it[0]) }
    if (tints.isEmpty()) return PocketStyle.plain
    fun about(t: Tint, reach: Int) = tints.filter { it.far(t) < reach * reach }
    fun held(t: Tint, reach: Int) = about(t, reach).sumOf { it.share }
    fun List<Tint>.most(reach: Int) = maxByOrNull { held(it, reach) * (s.grey + it.vivid / 255f) }
    val face = lit(about(tints.most(s.near) ?: return PocketStyle.plain, s.near))
    val stripe = tints.filter { it.far(face) > s.apart * s.apart }.most(s.close)?.takeIf { held(it, s.close) > s.least * all }?.let { lit(about(it, s.close)) }
    val ground = face.colour(max(0, s.darkest - max(face.r, max(face.g, face.b))))
    return PocketColours(ground, inkOn(ground), stripe?.colour() ?: Color(ground.red * s.shade, ground.green * s.shade, ground.blue * s.shade))
}

/** The lightest part of `tints` as one: a canister is round, so its label's true colour is where the light falls. */
private fun lit(tints: List<Tint>): Tint {
    val sorted = tints.sortedByDescending { it.r + it.g + it.b }
    val most = tints.sumOf { it.share } * PocketReading.lit
    var n = 0
    val kept = sorted.takeWhile { t -> (n < most).also { n += t.share } }
    val of = kept.sumOf { it.share }
    return Tint(of, kept.sumOf { it.share * it.r } / of, kept.sumOf { it.share * it.g } / of, kept.sumOf { it.share * it.b } / of)
}

private fun Tint.colour(raised: Int = 0) = Color(min(255, r + raised), min(255, g + raised), min(255, b + raised))

/** White where it reads on `ground` at large text's contrast, else the dark ink. */
internal fun inkOn(ground: Color): Color = if (contrast(PocketStyle.inkLight, ground) >= PocketReading.legible) PocketStyle.inkLight else PocketStyle.inkDark

/** WCAG's contrast of two colours. */
fun contrast(a: Color, b: Color): Float {
    val (x, y) = a.luminance() to b.luminance()
    return (max(x, y) + 0.05f) / (min(x, y) + 0.05f)
}

/** How a label is read: the part looked at, as shares of its square, and what counts as one colour, in 8-bit distances. */
private object PocketReading {
    const val left = 16f / 48f
    const val right = 32f / 48f
    const val top = 9f / 48f
    const val bottom = 42f / 48f
    /** About this many samples along the square's side. */
    const val across = 96
    const val bits = 5
    const val near = 56
    const val close = 48
    const val apart = 110
    /** What a grey weighs beside a vivid colour, and the least share of the label a stripe's colour holds. */
    const val grey = 0.35f
    const val least = 0.03f
    const val lit = 0.4f
    /** A black label is raised to this, or its pocket would sink into the ground; a stripe with no colour is this much of the face. */
    const val darkest = 0x2C
    const val shade = 0.6f
    const val legible = 3f
}
