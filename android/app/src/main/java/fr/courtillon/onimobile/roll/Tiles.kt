package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.DS
import uniffi.oni_mobile_ffi.Extent
import kotlin.math.max
import kotlin.math.min

/** A frame's width over its height as its tile shows it; a frame whose file was not read is taken for a 3:2. */
internal fun aspectOf(size: Extent?): Float =
    if (size == null || size.width <= 0.0 || size.height <= 0.0) DS.StripStyle.aspectUnknown else (size.width / size.height).toFloat()

/** The frames past either side of those in sight whose tiles are drawn ahead; twice as far, a tile is let go (40 MB at most). */
internal const val TILE_REACH = 60

/**
 * The tile to draw next among `count`, `done` passed over: every one in `seen` first, then those within `reach` of it,
 * each the nearest to `gate`, the frame ahead before the one behind; none when every one of them is drawn.
 */
internal fun nextTile(count: Int, gate: Int, seen: IntRange, reach: Int, done: (Int) -> Boolean): Int? {
    fun outward(lo: Int, hi: Int): Int? {
        if (lo > hi) return null
        val from = gate.coerceIn(lo, hi)
        for (d in 0..max(from - lo, hi - from)) {
            if (from + d <= hi && !done(from + d)) return from + d
            if (d > 0 && from - d >= lo && !done(from - d)) return from - d
        }
        return null
    }
    if (seen.isEmpty()) return outward(max(gate - reach, 0), min(gate + reach, count - 1))
    return outward(max(seen.first, 0), min(seen.last, count - 1))
        ?: outward(max(seen.first - reach, 0), min(seen.last + reach, count - 1))
}

/** The tiles of `held` lying farther than twice `reach` from `seen`, which go so a long roll's tiles never fill memory. */
internal fun farTiles(held: Collection<Int>, seen: IntRange, reach: Int): List<Int> =
    if (seen.isEmpty()) emptyList() else held.filter { it < seen.first - 2 * reach || it > seen.last + 2 * reach }

/**
 * When a tile landed at `now` may show: at once, or `revealStaggerMs` after the last one shown when that one landed
 * within `revealWindowMs`, so tiles drawn together come up one after another, outward from the gate.
 */
internal fun revealAt(now: Long, lastLanded: Long?, lastShown: Long?): Long =
    if (lastLanded == null || lastShown == null || now - lastLanded >= DS.StripStyle.revealWindowMs) now
    else max(now, lastShown + DS.StripStyle.revealStaggerMs)
