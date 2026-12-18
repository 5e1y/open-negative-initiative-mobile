package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.blocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The panel laid flat, and where it opens for the row the hand left lit. */
class PanelItemsTest {
    private val blocks = blocks(french = false)
    private val all = panelItems(blocks, emptySet())

    @Test
    fun eachBlockIsItsHeadThenItsControls() = alone {
        assertEquals(blocks.size + blocks.sumOf { it.controls.size }, all.size)
        assertTrue(all.first() is PanelItem.Head)
        // A folded block keeps its head alone.
        val folded = panelItems(blocks, setOf(blocks[0].name))
        assertEquals(all.size - blocks[0].controls.size, folded.size)
        assertTrue(folded[1] is PanelItem.Head)
    }

    @Test
    fun theLitRowIsTheDialsControl() = alone {
        val lit = litOf(all, "contrast", null)!!
        assertTrue(lit.cued)
        assertEquals("contrast", (all[lit.index] as PanelItem.Row).control.id())
        // A slider's keys are its slider's row.
        val keyed = litOf(all, "exposure$KEYED", null)!!
        assertEquals("exposure", (all[keyed.index] as PanelItem.Row).control.id())
    }

    @Test
    fun noDialOpensAtTheTopUncued() = alone {
        assertNull(litOf(all, null, null))
        assertNull(litOf(all, "gone", null))
    }

    @Test
    fun aControlGoneOpensAtItsBlocksHead() = alone {
        val lit = litOf(all, "gone", blocks[2].name)!!
        assertEquals(false, lit.cued)
        assertEquals(blocks[2].name, (all[lit.index] as PanelItem.Head).block.name)
        // Twin: a block gone too opens at the top.
        assertNull(litOf(all, "gone", "nowhere"))
    }

    @Test
    fun theDialsBlockIsFound() = alone {
        assertEquals(blocks[3].name, blockOf(blocks, "exposure$KEYED")?.name)
        assertNull(blockOf(blocks, "gone"))
        assertNull(blockOf(blocks, null))
    }
}
