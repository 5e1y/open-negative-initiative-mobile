package fr.courtillon.onimobile.roll

/**
 * The photo indices a pile shows, top first (home.md §6.4). `open` is the photo left on (none: the first developed),
 * `flat` the flat-field, `prepared[i]` and `edited[i]` per photo; `depth` = pileDepth(photos counted).
 * Top: `open`. Then edited prepared photos nearest to `open` by index (ties: the later one first); then prepared photos
 * at ⌊k·n/depth⌋ for k = 1… (n = photo count), the next index up when one is taken; then, only to fill, unprepared ones
 * by the same spacing. Never `flat`, never a photo twice. A roll with no photo prepared: the spacing alone, from index 0.
 */
fun pileTiles(n: Int, open: Int?, flat: Int?, prepared: List<Boolean>, edited: List<Boolean>, depth: Int): List<Int> {
    val photos = (0 until n).filter { it != flat }
    val want = minOf(depth, photos.size)
    if (want <= 0) return emptyList()
    fun ready(i: Int) = prepared.getOrElse(i) { false }
    val out = mutableListOf<Int>()
    // Each spaced place, or the next index up in `pool` (round past the last), then the pool's rest in order.
    fun spaced(pool: List<Int>, from: Int) {
        for (k in from until depth) {
            if (out.size >= want) return
            val at = k * n / depth
            (pool.filter { it >= at } + pool.filter { it < at }).firstOrNull { it !in out }?.let { out += it }
        }
        pool.filter { it !in out }.forEach { if (out.size < want) out += it }
    }
    val ready = photos.filter(::ready)
    if (ready.isEmpty()) {
        spaced(photos, 0)
        return out
    }
    out += open?.takeIf { it in photos } ?: ready.first()
    val top = out.first()
    ready.filter { it != top && edited.getOrElse(it) { false } }
        .sortedWith(compareBy<Int> { kotlin.math.abs(it - top) }.thenByDescending { it })
        .forEach { if (out.size < want) out += it }
    spaced(ready, 1)
    spaced(photos.filter { !ready(it) }, 1)
    return out
}
