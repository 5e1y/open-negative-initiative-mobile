package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The Settings key opens the panel on the lit row: its block unfolded, and only its block. */
class UnfoldLitTest {
    // Layoutlib's context, which the model's resources and preferences are read through.
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun unfoldsOnlyTheDialsBlock() = alone {
        val names = m.blocks.map { it.name }
        m.pick("contrast")
        m.folded = names.toSet()
        m.unfoldLit()
        assertEquals(names.toSet() - m.blocks[3].name, m.folded)
        // Once unfolded it stays: opening again changes nothing.
        m.unfoldLit()
        assertEquals(names.toSet() - m.blocks[3].name, m.folded)
    }

    @Test
    fun aControlGoneUnfoldsTheBlockItLayIn() = alone {
        m.pick("contrast")
        val lighting = m.blocks[3]
        m.blocks = m.blocks.map { b -> if (b == lighting) b.copy(controls = b.controls.filter { it.id() != "contrast" }) else b }
        m.folded = setOf(lighting.name)
        m.unfoldLit()
        assertEquals(emptySet<String>(), m.folded)
    }

    @Test
    fun noDialUnfoldsNothing() = alone {
        m.folded = setOf(m.blocks[0].name)
        m.dial = null
        m.unfoldLit()
        assertEquals(setOf(m.blocks[0].name), m.folded)
    }
}
