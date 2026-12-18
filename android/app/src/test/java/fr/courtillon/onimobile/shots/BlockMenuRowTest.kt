package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The ⋯ menu's row that puts the open effect's category back on its prepared settings. */
class BlockMenuRowTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    /** Température open: Couleur has moved, the row is offered, named by its category. */
    @Test
    fun editorMenuBlockReset() {
        m.pick("temperature")
        paparazzi.snapshot("editor_menu_block_reset") { Screen { EditorScreen(m, menu = true) } }
    }

    /** The flat-field's block untouched: the row stays, disabled, saying it is at rest. */
    @Test
    fun editorMenuBlockRest() {
        m.blocks = idleBlocks(french = true)
        m.pick("flat.amount")
        paparazzi.snapshot("editor_menu_block_rest") { Screen { EditorScreen(m, menu = true) } }
    }
}
