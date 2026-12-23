package fr.courtillon.onimobile.roll

/**
 * Something that went wrong, said by where it came from: the screen picks its words by `kind`, the engine's own words
 * (`reason`) folded under Details. `fault` is an engine or IO fault, whose log is offered; `recover` is the way on.
 */
data class Trouble(
    val kind: Kind,
    val reason: String,
    val fault: Boolean,
    /** An export's photos already written when it stopped, and its whole count, both counted over the whole export. */
    val n: Int = 0,
    val total: Int = 0,
    val recover: (() -> Unit)? = null,
    /** The way on moves to the next photo rather than trying this one again. */
    val onward: Boolean = false,
    /** The same thing asked once more, beside the way on. */
    val retry: (() -> Unit)? = null,
) {
    enum class Kind { OPEN_ROLL, READ_ONLY, OPEN_PHOTO, EXPORT, KEEP, MEASURE, OTHER }
}

/** A passing fact, said a moment on the chrome's edge; `on` is the screen it belongs to, any screen if none. */
data class Notice(val kind: NoticeKind, val action: NoticeAction? = null, val id: Int = 0, val on: Step? = null, val words: String? = null)

/** What a touch just did, in words, gone by itself. */
data class Aside(val words: String, val id: Int)

enum class NoticeKind { FALLBACK, UNLENT, BASE_SET, ROLL_BASE_SET, EXPORTS_SKIPPED, RESTORED, CLOSED_MEMORY, CLOSED_CRASH, CLOSED_PREPARE, FIXED_INNER, PREP_STOPPED, PREP_FAILED, WHISPER_BEFORE, WHISPER_FULL, WHISPER_MARKS, RESET, PASTED, PREPARE_WAITS, PHOTO_EXPORTED, SAID }

/** The one thing a notice offers: taking back what was just done, or the words behind it. */
sealed class NoticeAction {
    class Undo(val run: () -> Unit) : NoticeAction()
    class Details(val reason: String) : NoticeAction()
    /** A way on of its own, `label` its key's words. */
    class Act(val label: Int, val run: () -> Unit) : NoticeAction()
    /** The file at `path` opened in the system's viewer. */
    class View(val path: String) : NoticeAction()
}

/**
 * The troubles waiting to be said: one card on screen, the others in turn after it; a reason said less than `window`
 * milliseconds ago, by `now`, is not said again unless the person asked for what failed once more.
 */
class TroubleQueue(private val window: Long, private val now: () -> Long) {
    private val waiting = ArrayDeque<Trouble>()
    private val said = mutableMapOf<String, Long>()

    var shown: Trouble? = null
        private set

    /** `t` shown, or queued behind the one shown; false if its reason was said within the window, unless asked `again`. */
    fun offer(t: Trouble, again: Boolean = false): Boolean {
        val at = now()
        val last = said[t.reason]
        if (!again && last != null && at - last < window) return false
        said[t.reason] = at
        if (shown == null) shown = t else waiting.addLast(t)
        return true
    }

    /** The card shown closed: the next one waiting, if any, is shown. */
    fun close(): Trouble? {
        shown = waiting.removeFirstOrNull()
        return shown
    }
}

/**
 * An export of `which` stopped by a failure: the photos it wrote (`written`, by roll index) stay, and it resumes with
 * those of `which` not written. `before` were written by the runs ahead of this one, so the count stays the export's.
 */
fun resumed(which: List<UInt>, written: List<UInt>, before: Int): Pair<List<UInt>, Int> {
    val left = which - written.toSet()
    return left to before + which.size - left.size
}

/**
 * Whether a photo refused `times` in a row moves on to `next` rather than trying itself again: from its second
 * refusal, when another photo is there to go to.
 */
fun onwardAfter(times: Int, next: Int?): Boolean = times >= 2 && next != null
