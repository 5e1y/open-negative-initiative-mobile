package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Words
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** Durations and decimals as each language writes them, read from the resources the phone reads. */
class VoiceFormatTest {
    /** A resource's words in `dir`, formatted as Android's getString does, in `locale`. */
    private fun say(dir: String, locale: Locale): (Int, Array<Int>) -> String {
        val words = Words.read(dir)
        val names = R.string::class.java.fields.associate { it.getInt(null) to it.name }
        return { id, args -> String.format(locale, words.getValue(names.getValue(id)), *args) }
    }

    @Test
    fun durationsInHumanSteps() {
        for ((dir, locale) in listOf("values-fr" to Locale.FRANCE, "values" to Locale.UK)) {
            val said = say(dir, locale)
            assertEquals("1\u202Fmin 15\u202Fs", duration(75.0, said))
            assertEquals("48\u202Fs", duration(48.4, said))
            assertEquals("2\u202Fmin", duration(120.0, said))
            // Twin: a second is rounded to the nearest, so 59.6 s is a whole minute.
            assertEquals("1\u202Fmin", duration(59.6, said))
        }
    }

    @Test
    fun decimalsThroughTheLocale() {
        assertEquals("0,48", decimal(0.48, 2, Locale.FRANCE))
        assertEquals("0.48", decimal(0.48, 2, Locale.UK))
        assertEquals("38,2", decimal(38.2, 1, Locale.FRANCE))
    }

    /** 17 December 2026 at noon, in UTC. */
    private val seventeenth = 1_797_508_800_000L

    @Test
    fun aDayIsWrittenInTheLocalesOrderItsWordsHeldTogether() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        assertEquals("17\u00A0déc.", day(seventeenth, "d MMM", Locale.FRANCE, utc))
        assertEquals("Dec\u00A017", day(seventeenth, "MMM d", Locale.US, utc))
    }

    @Test
    fun theCoverSaysWhenOrHowManyChangedSince() {
        for ((dir, locale) in listOf("values-fr" to Locale.FRANCE, "values" to Locale.US)) {
            val words = Words.read(dir)
            val on = { d: String -> String.format(locale, words.getValue("exported_on"), d) }
            val since = { n: Int -> String.format(locale, words.getValue("exported_changed_since#${if (n == 1) "one" else "other"}"), n) }
            val pattern = if (locale == Locale.FRANCE) "d MMM" else "MMM d"
            val utc = java.util.TimeZone.getTimeZone("UTC")
            val said = { changed: Int -> exportedSaid(seventeenth, changed, { day(it, pattern, locale, utc) }, on, since) }
            if (locale == Locale.FRANCE) {
                assertEquals("Exporté · 17\u00A0déc.", said(0))
                assertEquals("Exporté · 3 modifiées depuis", said(3))
                assertEquals("Exporté · 1 modifiée depuis", said(1))
                // The shorter words a narrow cover falls back on.
                assertEquals("Exporté · 3 modifiées", String.format(locale, words.getValue("exported_changed#other"), 3))
            } else {
                assertEquals("Exported · Dec\u00A017", said(0))
                assertEquals("Exported · 3 changed since", said(3))
            }
        }
    }
}
