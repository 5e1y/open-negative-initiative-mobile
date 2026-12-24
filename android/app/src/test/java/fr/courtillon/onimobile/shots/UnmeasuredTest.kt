package fr.courtillon.onimobile.shots

import android.content.Context
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The shot roll with two frames its Prepare left out, the first of them on show: its tile on the stage, its band's key the one accent. */
private fun unmeasured(context: Context): RollModel = model(context).apply {
    roll = roll().let { r -> r.copy(prepared = r.prepared.mapIndexed { i, measured -> measured && i != 5 && i != 6 }) }
    unmeasured = 5
}

/** An unmeasured photo opened: the grey tiles and the hollow dot in the strip, the band at the photo's foot. */
class UnmeasuredTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun editorUnmeasured() {
        val m = unmeasured(paparazzi.context)
        paparazzi.snapshot("editor_unmeasured") { Screen { EditorScreen(m) } }
    }
}

/** The same on a phone on its side: the dot on the photo's side of the column, the band clear of the rail. */
class UnmeasuredLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun editorUnmeasured() {
        val m = unmeasured(paparazzi.context)
        paparazzi.snapshot("editor_unmeasured_landscape") { Screen { EditorScreen(m) } }
    }
}
