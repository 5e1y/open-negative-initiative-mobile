package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import fr.courtillon.onimobile.R
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone
import java.util.Locale
import kotlin.math.roundToInt

/** `x` with `places` decimals as `locale` writes it: 0,48 in French, 0.48 in English. */
fun decimal(x: Double, places: Int, locale: Locale): String = NumberFormat.getInstance(locale).apply {
    minimumFractionDigits = places
    maximumFractionDigits = places
}.format(x)

/** `x` as the language the screen speaks writes it. */
@Composable
fun decimal(x: Double, places: Int): String = decimal(x, places, LocalConfiguration.current.locales[0])

/** `seconds` in human steps, 48 s, 2 min or 1 min 15 s, each step's words read by `say` from its resource. */
fun duration(seconds: Double, say: (Int, Array<Int>) -> String): String {
    val s = seconds.roundToInt()
    return when {
        s < 60 -> say(R.string.dur_s, arrayOf(s))
        s % 60 == 0 -> say(R.string.dur_min, arrayOf(s / 60))
        else -> say(R.string.dur_min_s, arrayOf(s / 60, s % 60))
    }
}

/** `seconds` in the words the screen speaks. */
@Composable
fun duration(seconds: Double): String {
    val words = LocalContext.current.resources
    return duration(seconds) { id, args -> words.getString(id, *args) }
}

/**
 * The day `atMs` falls on in `zone`, as `pattern` (the locale's best for "dMMM") writes it in `locale`, its words held
 * together: 17 déc., Dec 17.
 */
fun day(atMs: Long, pattern: String, locale: Locale, zone: TimeZone = TimeZone.getDefault()): String =
    SimpleDateFormat(pattern, locale).apply { timeZone = zone }.format(Date(atMs)).replace(' ', '\u00A0')

/** A roll's export as its cover says it: the day it was written, or how many photos changed since. */
fun exportedSaid(atMs: Long, changed: Int, day: (Long) -> String, on: (String) -> String, since: (Int) -> String): String =
    if (changed > 0) since(changed) else on(day(atMs))
