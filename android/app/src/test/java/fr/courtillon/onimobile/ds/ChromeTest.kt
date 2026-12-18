package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bar's geometry as `chrome` lays it, on the phones it meets, upright and on their side. */
class ChromeTest {
    private val s = DS.BarStyle
    // Upright, both ends keep the portrait gutter: 20 dp.
    private val edge = DS.Touch.edge
    private val widths = listOf(335, 340, 352, 360, 393, 411, 470, 600).map { it.dp }
    private val heights = listOf(360, 393, 411).map { it.dp }
    // "Exporter" in the Button role, as wide as the phone measures it.
    private val word = 68.dp
    private val near = 0.01f

    private fun close(expected: Dp, actual: Dp, what: String) = assertEquals(what, expected.value, actual.value, near)

    /** All a bar lays along its length: the room at both ends, six keys, Export and the air between them. */
    private fun Chrome.sum() = start + box * 6 + exportBox + spare + gap * 2 + exportGap + end

    @Test
    fun backsInkAndExportsFaceSitAsFarFromEitherSide() {
        for (w in widths) {
            val c = chrome(w, edge, edge, word)
            val ink = c.start + (c.box - s.backInk) / 2
            val face = c.end + (c.box - s.export) / 2
            // Short of room even at the least air, both ends give alike, so they stay mirrored while both can.
            if (c.gap > s.gapLeast) {
                close(edge, ink, "Back's ink at $w")
                close(edge, face, "Export's face at $w")
            } else {
                assertTrue("Back's ink at $ink, short of the room, gives way", ink <= edge)
                if (c.start > 0.dp) close(ink, face, "the ends mirrored at $w")
            }
        }
    }

    @Test
    fun theGroupsKeepTheirAirAndExportALittleMore() {
        for (w in widths) {
            val c = chrome(w, edge, edge, word)
            assertTrue("gap ${c.gap} at $w", c.gap >= s.gapLeast && c.gap <= s.gap)
            close(c.gap + s.exportAir, c.exportGap, "Export's air at $w")
        }
        // Twin: a phone too narrow for full air gives some up, never under the least; shorter still, the ends yield
        // alike, never a gap.
        assertTrue(chrome(352.dp, edge, edge, word).gap < s.gap)
        for (w in listOf(340.dp, 335.dp)) {
            val least = chrome(w, edge, edge, word)
            assertEquals(s.gapLeast, least.gap)
            close(w, least.sum(), "the bar's length at $w")
        }
    }

    @Test
    fun everyKeyFitsAndNoneIsLeftOut() {
        for (w in widths) {
            val c = chrome(w, edge, edge, word)
            assertTrue("${c.sum()} over $w", c.sum().value <= w.value + near)
            assertTrue(c.spare >= 0.dp)
            // Whatever is spare goes to the crumb's slot: the bar fills its length exactly.
            if (c.spare > 0.dp) close(w, c.sum(), "the bar's length at $w")
        }
    }

    @Test
    fun aNarrowBarTightensItsBoxesAndOnlyAWideOneShowsTheWord() {
        for (w in widths) {
            val c = chrome(w, edge, edge, word)
            assertEquals("box at $w", if (w < s.narrow) s.tight else s.key, c.box)
            // At the 20 dp gutter, 470 dp leaves the word a few dp short: only the widest bar shows it.
            assertEquals("word at $w", w >= 600.dp, c.worded)
            close(if (c.worded) pill(word) + (c.box - s.export) else c.box, c.exportBox, "Export's box at $w")
        }
        assertFalse("no word, no pill", chrome(600.dp, edge, edge, null).worded)
    }

    @Test
    fun theRailSpreadsItsGroupsAndGivesExportALittleMore() {
        for (h in heights) {
            val c = chrome(h, s.railTop, s.railFoot, null, vertical = true)
            assertEquals("box at $h", if (h < s.narrow) s.tight else s.key, c.box)
            close(s.exportAir, c.exportGap - c.gap, "Export's air at $h")
            close(c.gap, c.spare, "Back's gap at $h")
            assertTrue(c.gap >= s.gapLeast)
            assertFalse(c.worded)
            close(h, c.sum(), "the rail's length at $h")
            // Back's ink as near its edge as its box lets it, Export's face its foot's height above the foot.
            val ink = c.start + (c.box - s.backInkTall) / 2
            val want = maxOf(s.railTop, (c.box - s.backInkTall) / 2)
            if (c.gap > s.gapLeast) close(want, ink, "Back's ink at $h")
            else assertTrue("Back's ink at $ink, short of the room, gives way", ink <= want)
            close(s.railFoot, c.end + (c.box - s.export) / 2, "Export's foot at $h")
        }
    }
}
