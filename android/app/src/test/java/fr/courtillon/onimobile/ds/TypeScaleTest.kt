package fr.courtillon.onimobile.ds

import androidx.compose.ui.text.TextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The closed type table: real steps, lines on the grid, tabular figures in figures alone, the font scale held. */
class TypeScaleTest {
    private val sizes = DS.Type.all.map { it.fontSize.value }.distinct().sorted()

    /** Any three sizes within `span` sp of each other, which the eye cannot tell apart as steps. */
    private fun crowded(sizes: List<Float>, span: Float): List<List<Float>> =
        sizes.windowed(3).filter { it.last() - it.first() <= span }

    @Test
    fun theScaleHasRealSteps() {
        assertEquals(emptyList<List<Float>>(), crowded(sizes, 2f))
        // Twin: the former steps, 13, 14 and 15 among them, crowd.
        assertTrue(crowded(listOf(13f, 14f, 15f, 16f, 19f, 21f), 2f).isNotEmpty())
    }

    @Test
    fun everyLineIsOnTheGrid() {
        for (style in DS.Type.all) assertEquals("${style.fontSize}/${style.lineHeight}", 0f, style.lineHeight.value % 2f, 0f)
        assertTrue(DS.Type.all.all { it.lineHeight.value >= it.fontSize.value })
    }

    private fun features(style: TextStyle) = style.fontFeatureSettings.orEmpty()

    @Test
    fun figuresAloneAreTabularAndNoZeroIsSlashed() {
        for (style in DS.Type.numbers) assertTrue("${style.fontSize} carries tnum", "tnum" in features(style))
        for (style in DS.Type.words) assertFalse("${style.fontSize} carries tnum", "tnum" in features(style))
        for (style in DS.Type.all) assertFalse("zero" in features(style))
        // A role set in capitals keeps its words' figures: case alone, never a slashed zero.
        assertEquals(DS.Type.caps, "case")
        // The carousel's lit value is a size above its name's role, the rest of the line alike.
        assertEquals(DS.Type.heading.fontSize.value + 1f, DS.Type.headingLit.fontSize.value)
        assertEquals(DS.Type.heading.lineHeight, DS.Type.headingLit.lineHeight)
    }

    @Test
    fun wordsGrowToTheirLimitAndABigFigureHoldsItsSize() {
        val at = { style: TextStyle -> DS.Type.clamp(style, 2f).fontSize.value * 2f }
        assertEquals(15f * DS.Type.maxScale, at(DS.Type.body), 1e-3f)
        assertEquals(28f * DS.Type.maxScale, at(DS.Type.zScreen), 1e-3f)
        assertEquals(15f * DS.Type.maxScale, at(DS.Type.figure), 1e-3f)
        assertEquals(56f, at(DS.Type.zFigure), 1e-3f)
        assertEquals(72f, at(DS.Type.mark), 1e-3f)
        assertEquals(40f, at(DS.Type.markCompact), 1e-3f)
        assertEquals(8f, at(DS.Type.railPrint), 1e-3f)
        // The line and the tracking scale with the size, so the line box stays the token's.
        assertEquals(56f, DS.Type.clamp(DS.Type.zFigure, 2f).lineHeight.value * 2f, 1e-3f)
        // Twin: under the limit nothing is touched.
        assertEquals(DS.Type.body, DS.Type.clamp(DS.Type.body, 1.2f))
    }

    @Test
    fun aScreensTitleIsAStepLessTallOnItsSide() {
        assertEquals(28f to 32f, DS.Type.zScreen.fontSize.value to DS.Type.zScreen.lineHeight.value)
        assertEquals(26f to 30f, DS.Type.zScreenWide.fontSize.value to DS.Type.zScreenWide.lineHeight.value)
    }
}
