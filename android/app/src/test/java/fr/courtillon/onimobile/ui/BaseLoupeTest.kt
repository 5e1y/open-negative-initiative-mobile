package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Test

/** The loupe on a stage of 1000 by 2000 pixels at 2 pixels a dp: 192 across, lifted 144, kept 16 inside. */
class BaseLoupeTest {
    private val stage = Rect(0f, 100f, 1000f, 2100f)
    private val d = Density(2f)

    @Test
    fun midStageItStandsAboveTheFinger() {
        assertEquals(Offset(500f, 856f), loupeCentre(Offset(500f, 1000f), stage, d))
    }

    @Test
    fun nearTheTopItFlipsUnderTheFinger() {
        // Above, its top would be at 100 + 16 exactly: still above. A pixel higher and it flips.
        assertEquals(Offset(500f, 212f), loupeCentre(Offset(500f, 356f), stage, d))
        assertEquals(Offset(500f, 499f), loupeCentre(Offset(500f, 355f), stage, d))
        assertEquals(Offset(500f, 264f), loupeCentre(Offset(500f, 120f), stage, d))
    }

    @Test
    fun itKeepsInsideBothSides() {
        assertEquals(Offset(112f, 856f), loupeCentre(Offset(20f, 1000f), stage, d))
        assertEquals(Offset(888f, 856f), loupeCentre(Offset(990f, 1000f), stage, d))
        assertEquals(Offset(112f, 264f), loupeCentre(Offset(-5f, 120f), stage, d))
    }

    @Test
    fun aStageTooNarrowCentresIt() {
        assertEquals(Offset(100f, 856f), loupeCentre(Offset(30f, 1000f), Rect(0f, 100f, 200f, 2100f), d))
    }
}
