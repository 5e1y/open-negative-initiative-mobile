package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/** An export's weight as the line under the format says it, and when the phone is told to lack the room. */
class WeightTextTest {
    /** A size as Android's short format writes it: a plain space before the unit in English, a no-break one in French. */
    private fun system(locale: Locale): (Long) -> String = { bytes ->
        val french = locale.language == "fr"
        val units = if (french) listOf("o", "ko", "Mo", "Go") else listOf("B", "kB", "MB", "GB")
        var value = bytes.toDouble()
        var unit = 0
        while (value > 900 && unit < units.lastIndex) {
            value /= 1000
            unit++
        }
        val figure = String.format(locale, if (value < 1) "%.2f" else if (value < 10) "%.1f" else "%.0f", value)
        figure + (if (french) "\u00A0" else " ") + units[unit]
    }

    /** This item's words in `dir`, their escapes resolved. */
    private fun words(dir: String): Map<String, String> {
        val text = File("src/main/res/$dir/strings_w2_48.xml").readText()
        return Regex("""<string name="(\w+)">(.*?)</string>""").findAll(text).associate { m ->
            m.groupValues[1] to Regex("""\\u([0-9a-fA-F]{4})""").replace(m.groupValues[2]) { it.groupValues[1].toInt(16).toChar().toString() }
        }
    }

    @Test
    fun anEstimateKeepsTwoSignificantFigures() {
        assertEquals(41_000_000L, significant(41_234_567L))
        assertEquals(1_100_000_000L, significant(1_149_999_999L))
        assertEquals(87L, significant(87L))
        assertEquals(0L, significant(0L))
        // Twin: half a step more rounds up, so the figure is rounded and not cut.
        assertEquals(1_200_000_000L, significant(1_150_000_000L))
    }

    @Test
    fun theWeightIsAboutAndItsUnitFollowsANarrowSpaceInBothLanguages() {
        assertEquals("≈\u00A041\u202FMo", weightText(41_234_567L, system(Locale.FRANCE)))
        assertEquals("≈\u00A041\u202FMB", weightText(41_234_567L, system(Locale.UK)))
        assertEquals("≈\u00A01,1\u202FGo", weightText(1_149_000_000L, system(Locale.FRANCE)))
        assertEquals("≈\u00A01.1\u202FGB", weightText(1_149_000_000L, system(Locale.UK)))
        // Twin: the system's own words carry the spaces the line replaces.
        assertEquals("41\u00A0Mo", system(Locale.FRANCE)(41_000_000L))
        assertEquals("41 MB", system(Locale.UK)(41_000_000L))
    }

    @Test
    fun theLineSaysThePurposeThenTheWeightOnceKnown() {
        val fr = words("values-fr")
        val en = words("values")
        assertEquals("Léger, pour partager · ≈\u00A040\u202FMo", weightLine(fr.getValue("export_purpose_jpeg"), weightText(40_000_000L, system(Locale.FRANCE))))
        assertEquals("Lossless, for editing · ≈\u00A01.1\u202FGB", weightLine(en.getValue("export_purpose_tiff"), weightText(1_100_000_000L, system(Locale.UK))))
        // Until the engine has weighed, the purpose stands alone.
        assertEquals("Sans perte, pour retoucher", weightLine(fr.getValue("export_purpose_tiff"), null))
    }

    @Test
    fun noRoomIsSaidWithBothSizes() {
        val fr = String.format(words("values-fr").getValue("export_no_room"), sizeText(1_100_000_000L, system(Locale.FRANCE)), sizeText(800_000_000L, system(Locale.FRANCE)))
        assertEquals("Pas assez de place\u202F: 1,1\u202FGo pour 800\u202FMo libres", fr)
        val en = String.format(words("values").getValue("export_no_room"), sizeText(1_100_000_000L, system(Locale.UK)), sizeText(800_000_000L, system(Locale.UK)))
        assertEquals("Not enough space: 1.1\u202FGB needed, 800\u202FMB free", en)
        assertEquals(words("values").keys, words("values-fr").keys)
    }

    @Test
    fun anExportPastNineTenthsOfTheRoomLeftDoesNotFit() {
        assertTrue(lacksRoom(901L, 1000L))
        assertTrue(lacksRoom(1_100_000_000L, 800_000_000L))
        // Twin: nine tenths exactly still fits, and an unknown weight or room never holds an export back.
        assertFalse(lacksRoom(900L, 1000L))
        assertFalse(lacksRoom(null, 1000L))
        assertFalse(lacksRoom(901L, null))
    }
}
