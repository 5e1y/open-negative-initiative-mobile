package fr.courtillon.onimobile.roll

import uniffi.oni_mobile_ffi.Exported

/** How an export's last run ended: every photo asked written, stopped by the hand, or a photo or the folder refused. */
enum class How { DONE, STOPPED, FAILED }

/**
 * An export as the sheet tells its end, over every run that resumed it: `asked` the roll indices first asked, in order,
 * `written` each photo's file by its index, the last run's `how` and fault (`failedAt` the photo, none when the folder
 * refused; `writing` when writing refused; the engine's `reason`), how many times each photo failed, the photos the
 * hand skipped, and the time spent.
 */
data class Ending(
    val asked: List<Int>,
    val written: Map<Int, String>,
    val folder: String,
    val jpeg: Boolean,
    val how: How,
    val failedAt: Int?,
    val writing: Boolean,
    val reason: String?,
    val tries: Map<Int, Int>,
    val skipped: Set<Int>,
    val seconds: List<Double>,
    val total: Double,
) {
    /** The photos still to write: not written, or written and no longer `current` (edited since), and not skipped. */
    fun left(current: (Int) -> Boolean): List<Int> = asked.filter { it !in skipped && !(it in written && current(it)) }

    val left: List<Int> get() = left { true }

    /** Every photo asked written in one export, none skipped. */
    val whole: Boolean get() = how == How.DONE && written.size == asked.size

    /** Photo `i`'s number as the person reads it, out of the `asked` count. */
    fun position(i: Int): Int = asked.indexOf(i) + 1

    /** The files lie outside the roll's folder at `rollFolder`, where a read-only roll's export goes. */
    fun elsewhere(rollFolder: String): Boolean = !folder.startsWith(rollFolder)

    /** The same photo failed twice: the next step offers to pass it. */
    val offersSkip: Boolean get() = how == How.FAILED && failedAt != null && (tries[failedAt] ?: 0) >= 2

    /** A resumed run merged in: its files added, its time summed, its end and fault the ending's own. */
    fun then(e: Exported): Ending {
        val run = of(asked, jpeg, e)
        return run.copy(
            written = written + run.written,
            folder = e.folder.ifEmpty { folder },
            tries = run.failedAt?.let { tries + (it to (tries[it] ?: 0) + 1) } ?: tries,
            skipped = skipped,
            seconds = if (seconds.size == run.seconds.size) seconds.zip(run.seconds) { a, b -> a + b } else run.seconds,
            total = total + run.total,
        )
    }

    companion object {
        /** The end of a first run over `asked`, in `jpeg` or TIFF; files mapped to their photos, never by order. */
        fun of(asked: List<Int>, jpeg: Boolean, e: Exported): Ending {
            val failure = e.failure
            val at = failure?.photo?.toInt()
            return Ending(
                asked = asked,
                written = e.photos.map { it.toInt() }.zip(e.files).toMap(),
                folder = e.folder,
                jpeg = jpeg,
                how = when {
                    failure != null -> How.FAILED
                    e.stopped -> How.STOPPED
                    else -> How.DONE
                },
                failedAt = at,
                writing = failure?.writing ?: false,
                reason = failure?.reason,
                tries = at?.let { mapOf(it to 1) } ?: emptyMap(),
                skipped = emptySet(),
                seconds = e.seconds,
                total = e.total,
            )
        }
    }
}
