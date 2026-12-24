package fr.courtillon.onimobile.roll

import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.Mark

/**
 * An export of a scope: `which` the photos its key writes, `changed` those not current in this format, `all` the scope,
 * `replaces` whether a file in this format is written over, `current` every photo exported as it stands, `fresh` whether
 * some of them have no file in this format yet.
 */
data class Plan(val which: List<Int>, val changed: Int, val all: Int, val replaces: Boolean, val current: Boolean, val fresh: Boolean) {
    /** Some photos stand exported in this format and others changed: the key offers only those. */
    val partial: Boolean get() = which.size < all

    /** The bytes its photos weigh, their share of the `whole` scope's. */
    fun share(whole: Long): Long = if (partial) whole * which.size / all else whole
}

/** A photo's file in format `jpeg` stands, current or not. */
private fun FrameMark.standsIn(jpeg: Boolean) = export != Mark.NONE && this.jpeg == jpeg

/** A photo exported in format `jpeg` as it stands now. */
fun FrameMark.currentIn(jpeg: Boolean) = export == Mark.CURRENT && this.jpeg == jpeg

/**
 * The export of the roll's `prepared` photos but its flat-field (`scopeRoll`), or of the `open` photo, in `jpeg` or TIFF,
 * read from each photo's mark: once the scope holds files in this format, only the photos not current are offered.
 */
fun plan(marks: List<FrameMark>, flat: Int?, open: Int?, scopeRoll: Boolean, jpeg: Boolean, prepared: (Int) -> Boolean = { true }): Plan {
    val mark = { i: Int -> marks.getOrElse(i) { UNMARKED } }
    val scope = scope(marks, flat, open, scopeRoll, prepared)
    val behind = scope.filter { !mark(it).currentIn(jpeg) }
    val recorded = scope.any { mark(it).standsIn(jpeg) }
    val which = if (recorded && behind.size in 1 until scope.size) behind else scope
    return Plan(which, behind.size, scope.size, which.any { mark(it).standsIn(jpeg) }, scope.isNotEmpty() && behind.isEmpty(), which.any { !mark(it).standsIn(jpeg) })
}

/** Every `prepared` photo of the roll but its flat-field, or the `open` photo alone. */
fun scope(marks: List<FrameMark>, flat: Int?, open: Int?, scopeRoll: Boolean, prepared: (Int) -> Boolean = { true }): List<Int> =
    if (scopeRoll) marks.indices.filter { it != flat && prepared(it) } else listOfNotNull(open)

/** A photo not yet read by the engine: nothing retouched, nothing exported, no look known. */
val UNMARKED = FrameMark(edited = false, export = Mark.NONE, jpeg = null, look = 0uL)

/** The photos whose look moved from `was` to `now`; one never read before moved from none. */
fun relooked(was: List<FrameMark>, now: List<FrameMark>): List<Int> =
    now.indices.filter { i -> was.getOrNull(i)?.look.let { it != null && it != UNMARKED.look && it != now[i].look } }
