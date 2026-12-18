package fr.courtillon.onimobile.roll

import android.content.Context
import android.text.format.DateFormat
import fr.courtillon.onimobile.R
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** The app's words by resource: a Context's, or a test's read from the same files. */
interface Words {
    fun string(id: Int, vararg args: Any): String
    fun plural(id: Int, n: Int, vararg args: Any): String
}

/** A Context's own words. */
fun Context.words(): Words = object : Words {
    override fun string(id: Int, vararg args: Any) = getString(id, *args)
    override fun plural(id: Int, n: Int, vararg args: Any) = resources.getQuantityString(id, n, *args)
}

/** How a time of day is written: French always on 24 hours as `21 h 40`, English as the phone is set. */
class Clock(private val locale: Locale, private val zone: ZoneId, private val hours24: Boolean) {
    fun time(wall: Long): String {
        val t = Instant.ofEpochMilli(wall).atZone(zone)
        return when {
            locale.language == "fr" -> "${t.hour}\u00A0h\u00A0%02d".format(t.minute)
            hours24 -> "%d:%02d".format(t.hour, t.minute)
            else -> "%d:%02d\u00A0%s".format((t.hour + 11) % 12 + 1, t.minute, if (t.hour < 12) "am" else "pm")
        }
    }

    /** Whether `wall` falls on a later day than `now`. */
    fun tomorrow(wall: Long, now: Long): Boolean =
        Instant.ofEpochMilli(wall).atZone(zone).toLocalDate().isAfter(Instant.ofEpochMilli(now).atZone(zone).toLocalDate())

    companion object {
        fun of(context: Context): Clock =
            Clock(context.resources.configuration.locales[0], ZoneId.systemDefault(), DateFormat.is24HourFormat(context))
    }
}

/** A phrase with one value set apart, which the screen draws brighter than its words. */
data class Said(val text: String, val value: IntRange = IntRange.EMPTY)

/** `template`'s words around `value`, the value found where it was put. */
private fun around(words: Words, id: Int, value: String): Said {
    val text = words.string(id, value)
    val at = text.indexOf(value)
    return Said(text, if (at < 0) IntRange.EMPTY else at until at + value.length)
}

/** What the time says for `e`, the wall clock reading `wall` now; null when there is nothing to say. */
fun said(e: Estimate, words: Words, clock: Clock, wall: Long): Said? = when (e) {
    Estimate.Idle -> null
    is Estimate.Estimating -> Said(words.string(R.string.estimating))
    Estimate.Writing -> Said(words.string(R.string.prep_writing))
    is Estimate.Ready -> when (val b = Band.of(e.left, wall)) {
        is Band.Clock -> around(words, if (clock.tomorrow(b.wall, wall)) R.string.ready_tomorrow else R.string.ready_at, clock.time(b.wall))
        is Band.Minutes -> around(words, R.string.left_about, words.string(R.string.dur_min, b.n))
        is Band.Seconds -> around(words, R.string.ready_in, words.string(R.string.dur_s, b.n))
    }
}

/** A run's finish in the app's words, as every screen and sheet says it; null when there is nothing to say. */
fun readyText(context: Context, e: Estimate, wall: Long = System.currentTimeMillis()): Said? =
    said(e.readAt(android.os.SystemClock.elapsedRealtime()), context.words(), Clock.of(context), wall)

/** The notification's line: the count, then the finish as a time of day the screen's time says too. */
fun noticeText(run: FrameRun, e: Estimate, words: Words, clock: Clock, wall: Long): String {
    if (e !is Estimate.Ready) return words.string(R.string.notif_count, run.done, run.total)
    // Under a quarter hour the screen counts down; the shade keeps the same finish as a time, to the minute.
    val at = when (val b = Band.of(e.left, wall)) {
        is Band.Clock -> b.wall
        else -> (wall + e.left + RunClock.MINUTE - 1) / RunClock.MINUTE * RunClock.MINUTE
    }
    val id = if (clock.tomorrow(at, wall)) R.string.notif_running_tomorrow else R.string.notif_running
    return words.string(id, run.done, run.total, clock.time(at))
}

/** Whether `name` already says `stock`, read without case, spaces or hyphens: `2024-11 Portra 400` holds `Portra 400`. */
fun holds(name: String, stock: String): Boolean {
    val bare = { s: String -> s.lowercase(Locale.ROOT).filterNot { it == ' ' || it == '-' || it == '\u00A0' } }
    return bare(stock).isNotEmpty() && bare(name).contains(bare(stock))
}

/** The eyebrow's facts after its verb: the film's type, then its stock unless the roll's name already says it. */
fun headFacts(type: String, stock: String?, name: String): String =
    if (stock.isNullOrBlank() || holds(name, stock)) type else "$type · $stock"
