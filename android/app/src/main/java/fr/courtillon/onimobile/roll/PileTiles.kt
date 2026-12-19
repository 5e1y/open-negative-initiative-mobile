package fr.courtillon.onimobile.roll

/**
 * The photo indices a pile shows, top first: the roll's own first photos in its order (owner, r32), the prepared ones
 * first, then, only to fill, unprepared ones in the same order. Never `flat`, never a photo twice; `depth` =
 * pileDepth(photos counted).
 */
fun pileTiles(n: Int, flat: Int?, prepared: List<Boolean>, depth: Int): List<Int> {
    val photos = (0 until n).filter { it != flat }
    val (ready, rest) = photos.partition { prepared.getOrElse(it) { false } }
    return (ready + rest).take(minOf(depth, photos.size).coerceAtLeast(0))
}
