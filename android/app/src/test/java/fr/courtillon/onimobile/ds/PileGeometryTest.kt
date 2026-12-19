package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pile's geometry (home.md §4): its depths, its jitter, the canister over the top print's corner, Home's columns. */
class PileGeometryTest {
    private val min = PileStyle.canisterMin.value
    private val max = PileStyle.canisterMax.value

    private fun laid(w: Float, aspects: List<Float>, seed: Int = 7) = pileLayout(w, aspects, seed, min, max)

    @Test
    fun eachDepthLaysItsPrintsTopFirst() {
        for (depth in 1..4) {
            val pile = laid(177.5f, List(depth) { 1.5f })
            assertEquals(depth, pile.prints.size)
            assertEquals(177.5f * PileStyle.boxRatio, pile.box.height, 0.001f)
            val top = pile.prints.first()
            assertEquals(PileStyle.topLean, top.lean, 0f)
            assertEquals(177.5f * PileStyle.anchorX, top.rect.center.x, 0.01f)
            assertEquals(pile.box.height * PileStyle.anchorY, top.rect.center.y, 0.01f)
            // Every print fits its share of the box.
            for (p in pile.prints) assertTrue(p.rect.width <= 177.5f * PileStyle.printFitW + 0.01f && p.rect.height <= pile.box.height * PileStyle.printFitH + 0.01f)
        }
        // A 3:2 print at 177.5 is 128 by 85; a 2:3 one 74 by 111.
        assertEquals(127.8f, laid(177.5f, listOf(1.5f)).prints[0].rect.width, 0.1f)
        assertEquals(110.8f, laid(177.5f, listOf(2f / 3f)).prints[0].rect.height, 0.1f)
    }

    @Test
    fun theJitterIsFixedBySeedAndHeldWithinItsReach() {
        val a = laid(177.5f, List(4) { 1.5f }, seed = 42)
        assertEquals(a, laid(177.5f, List(4) { 1.5f }, seed = 42))
        val layers = PileStyle.layers.getValue(4)
        for (seed in 0 until 50) {
            val pile = laid(177.5f, List(4) { 1.5f }, seed)
            pile.prints.drop(1).forEachIndexed { i, p ->
                val layer = layers[layers.lastIndex - 1 - i]
                assertTrue("$seed $i ${p.lean}", kotlin.math.abs(p.lean - layer.lean) <= PileStyle.jitter + 1e-4f)
            }
        }
        assertTrue((0 until 10).map { laid(177.5f, List(3) { 1.5f }, it).prints.last().lean }.toSet().size > 1)
    }

    @Test
    fun theCanisterLiesOverTheTopPrintsCornerInsideTheBox() {
        for (aspect in listOf(1.5f, 2f / 3f)) for (w in listOf(152f, 177.5f, 146f, 160f)) {
            val pile = laid(w, listOf(aspect, 1.5f, 1.5f))
            val c = pile.canister.rect
            val top = pile.prints.first().rect
            val artLeft = c.left + PileStyle.artLeft * c.width
            val artRight = c.left + PileStyle.artRight * c.width
            val artTop = c.top + PileStyle.artTop * c.width
            val artBottom = c.top + PileStyle.artBottom * c.width
            // Over the print's bottom-right corner: the art straddles its right edge and its foot.
            assertTrue("$aspect $w", artLeft < top.right && artRight > top.right)
            assertTrue("$aspect $w", artTop < top.bottom && artBottom > top.bottom)
            assertTrue("$aspect $w", artRight <= w + 0.01f && artBottom <= pile.box.height + 0.01f)
            assertEquals(PileStyle.canisterLean, pile.canister.lean, 0f)
        }
    }

    @Test
    fun theCanisterClampsToItsSides() {
        // Upright at 360 and 411, on its side at 914, and the empty table.
        assertEquals(57.76f, laid(152f, listOf(1.5f)).canister.rect.width, 0.01f)
        assertEquals(67.45f, laid(177.5f, listOf(1.5f)).canister.rect.width, 0.01f)
        assertEquals(min, laid(100f, listOf(1.5f)).canister.rect.width, 0f)
        assertEquals(max, laid(400f, listOf(1.5f)).canister.rect.width, 0f)
        assertEquals(pileCanisterSide(160.dp).value, laid(160f, listOf(1.5f)).canister.rect.width, 0.01f)
    }

    @Test
    fun homeColumnsFitTheirCells() {
        assertEquals(listOf(1, 1, 1, 1, 2), listOf(320, 371, 560, 800, 900).map { DS.HomeStyle.columns(it.dp) })
    }
}
