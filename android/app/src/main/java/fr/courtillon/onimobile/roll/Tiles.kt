package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.DS
import uniffi.oni_mobile_ffi.Extent
import kotlin.math.abs
import kotlin.math.max

/** A frame's width over its height as its tile shows it; a frame whose file was not read is taken for a 3:2. */
internal fun aspectOf(size: Extent?): Float =
    if (size == null || size.width <= 0.0 || size.height <= 0.0) DS.StripStyle.aspectUnknown else (size.width / size.height).toFloat()

/**
 * The tile to draw next among `count`: the nearest to `gate` that `done` does not hold, one in `seen` before one out
 * of sight as far, the frame ahead before the one behind; none when every tile is drawn.
 */
internal fun nextTile(count: Int, gate: Int, seen: IntRange, done: (Int) -> Boolean): Int? =
    (0 until count).filterNot(done).minWithOrNull(compareBy<Int>({ abs(it - gate) }, { it !in seen }, { it < gate }))

/**
 * When a tile landed at `now` may show: at once, or `revealStaggerMs` after the last one shown when that one landed
 * within `revealWindowMs`, so tiles drawn together come up one after another, outward from the gate.
 */
internal fun revealAt(now: Long, lastLanded: Long?, lastShown: Long?): Long =
    if (lastLanded == null || lastShown == null || now - lastLanded >= DS.StripStyle.revealWindowMs) now
    else max(now, lastShown + DS.StripStyle.revealStaggerMs)
