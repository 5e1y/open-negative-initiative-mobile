package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The eyebrow says the stock only where the roll's name does not. */
class PrepHeadTest {
    @Test
    fun aNameThatSaysTheStockLeavesItOut() = alone {
        assertEquals("Couleur", headFacts("Couleur", "Portra 400", "2024-11 Portra 400"))
        assertEquals("Couleur", headFacts("Couleur", "Portra 400", "portra-400 à Lisbonne"))
        assertEquals("Couleur", headFacts("Couleur", "Portra 400", "PORTRA400"))
    }

    @Test
    fun aNameThatDoesNotSaysTheStockAfterTheType() = alone {
        assertEquals("Couleur · Portra 400", headFacts("Couleur", "Portra 400", "Lisbonne, novembre"))
        // Twin: a near stock is another stock.
        assertEquals("N&B · HP5 Plus", headFacts("N&B", "HP5 Plus", "2024 HP5"))
    }

    @Test
    fun noStockChosenSaysTheTypeAlone() = alone {
        assertEquals("Couleur", headFacts("Couleur", null, "Lisbonne"))
        assertEquals("Couleur", headFacts("Couleur", " ", "Lisbonne"))
        assertFalse(holds("Lisbonne", ""))
        assertTrue(holds("a-b c", "AB C"))
    }
}
