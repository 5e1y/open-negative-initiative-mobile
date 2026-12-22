package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.Work
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.Mark

/**
 * An export of a scope: `which` the photos its key writes, `changed` those not current in this format, `all` the scope,
 * `replaces` whether a file in this format is written over, `current` every photo exported as it stands.
 */
data class Plan(val which: List<Int>, val changed: Int, val all: Int, val replaces: Boolean, val current: Boolean) {
    /** Some photos stand exported in this format and others changed: the key offers only those. */
    val partial: Boolean get() = which.size < all
}

/** A photo's file in format `jpeg` stands, current or not. */
private fun FrameMark.standsIn(jpeg: Boolean) = export != Mark.NONE && this.jpeg == jpeg

/** A photo exported in format `jpeg` as it stands now. */
fun FrameMark.currentIn(jpeg: Boolean) = export == Mark.CURRENT && this.jpeg == jpeg

/**
 * The export of the roll but its flat-field (`scopeRoll`), or of the `open` photo, in `jpeg` or TIFF, read from each
 * photo's mark: once the scope holds files in this format, only the photos not current are offered.
 */
fun plan(marks: List<FrameMark>, flat: Int?, open: Int?, scopeRoll: Boolean, jpeg: Boolean): Plan {
    val mark = { i: Int -> marks.getOrElse(i) { UNMARKED } }
    val scope = scope(marks, flat, open, scopeRoll)
    val behind = scope.filter { !mark(it).currentIn(jpeg) }
    val recorded = scope.any { mark(it).standsIn(jpeg) }
    val which = if (recorded && behind.size in 1 until scope.size) behind else scope
    return Plan(which, behind.size, scope.size, which.any { mark(it).standsIn(jpeg) }, scope.isNotEmpty() && behind.isEmpty())
}

/** Every photo of the roll but its flat-field, or the `open` photo alone. */
fun scope(marks: List<FrameMark>, flat: Int?, open: Int?, scopeRoll: Boolean): List<Int> =
    if (scopeRoll) marks.indices.filter { it != flat } else listOfNotNull(open)

/** How the strip marks the photo, under its tile: its export first, else whether it was retouched. */
fun FrameMark.work(): Work = when (export) {
    Mark.CURRENT -> Work.CURRENT
    Mark.STALE -> Work.STALE
    Mark.NONE -> if (edited) Work.EDITED else Work.NONE
}

/** A photo not yet read by the engine: nothing retouched, nothing exported, no look known. */
val UNMARKED = FrameMark(edited = false, export = Mark.NONE, jpeg = null, look = 0uL)

/** The photos whose look moved from `was` to `now`; one never read before moved from none. */
fun relooked(was: List<FrameMark>, now: List<FrameMark>): List<Int> =
    now.indices.filter { i -> was.getOrNull(i)?.look.let { it != null && it != UNMARKED.look && it != now[i].look } }
