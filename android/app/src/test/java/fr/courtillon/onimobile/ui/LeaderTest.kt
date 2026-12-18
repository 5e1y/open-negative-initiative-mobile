package fr.courtillon.onimobile.ui

import org.junit.Assert.assertTrue
import org.junit.Test

class LeaderTest {
    @Test
    fun noMarkCrossesTheTongue() {
        for (width in listOf(300f, 1080f, 2400f)) {
            val full = 326f
            val marks = leaderMarks(width, full, clear = 17f, hole = 18f, pitch = 34f, print = 150f, printPitch = 420f)
            assertTrue(marks.top.isNotEmpty() || width < full + 60f)
            assertTrue(marks.top.all { it >= full })
            assertTrue(marks.prints.all { it >= full })
            // None runs off the band's end, and the foot runs the whole length.
            assertTrue((marks.top + marks.foot).all { it + 18f <= width })
            assertTrue(marks.prints.all { it + 150f <= width })
            assertTrue(marks.foot.first() < full)
        }
    }
}
