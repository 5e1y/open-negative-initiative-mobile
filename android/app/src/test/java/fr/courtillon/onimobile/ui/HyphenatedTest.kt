package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a swatch's French name may break: at its syllables, never leaving a mute ending alone. */
class HyphenatedTest {
    private fun parts(name: String) = hyphenated(name).replace('\u00AD', '-')

    @Test
    fun aWordBreaksAtItsSyllables() {
        assertEquals("Tem-pé-ra-ture", parts("Température"))
        assertEquals("Dé-pous-sié-rage", parts("Dépoussiérage"))
        assertEquals("Con-traste", parts("Contraste"))
        assertEquals("Vi-gne-tage", parts("Vignetage"))
        assertEquals("At-té-nua-tion du halo", parts("Atténuation du halo"))
        // A mute ending stays with its syllable.
        assertEquals("ma-trice chro-ma-tique", parts("matrice chromatique"))
    }

    @Test
    fun aShortWordAndTheLettersThemselvesAreLeftAlone() {
        assertEquals("Teinte", parts("Teinte"))
        assertEquals("Poser le noir", parts("Poser le noir"))
        for (name in listOf("Température", "Matrice de l’appareil", "Exposition")) assertEquals(name, hyphenated(name).filter { it != '\u00AD' })
    }
}
