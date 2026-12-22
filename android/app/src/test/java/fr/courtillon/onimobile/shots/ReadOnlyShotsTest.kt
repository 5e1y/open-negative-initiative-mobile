package fr.courtillon.onimobile.shots

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.ReadOnlyChip
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** A roll on a card the phone cannot write to: its grey chip by Back, in Prepare's step line, and what it says tapped. */
abstract class ReadOnlyShots(locale: String, landscape: Boolean, private val suffix: String) {
    @get:Rule
    val paparazzi = paparazzi(locale, if (landscape) phoneOnItsSide(locale) else phone(locale))

    private val french = locale == "fr"

    @After
    fun after() = done()

    @Test
    fun editorReadOnly() {
        val m = model(paparazzi.context, french).apply { readOnly = READ_ONLY }
        paparazzi.snapshot("editor_read_only$suffix") { Screen { EditorScreen(m) } }
    }

    /** The chip tapped: what read-only means, and a neutral key; the system's words stay in the log. */
    @Test
    fun editorReadOnlyTold() {
        val m = model(paparazzi.context, french).apply { readOnly = READ_ONLY }
        paparazzi.snapshot("editor_read_only_told$suffix") {
            Screen {
                EditorScreen(m)
                ReadOnlyChip(m.readOnly, Modifier.alpha(0f), told = true)
            }
        }
    }

    /** Prepare's first step: the chip on the step's line, its key « Préparer quand même ». */
    @Test
    fun prepareFilmReadOnly() {
        val m = model(paparazzi.context, french, Step.FILM).apply { readOnly = READ_ONLY }
        paparazzi.snapshot("prepare_1_film_read_only$suffix") { Screen { Inspected { FilmStep(m) } } }
    }
}

class ReadOnlyFrenchTest : ReadOnlyShots("fr", false, "")
class ReadOnlyFrenchLandscapeTest : ReadOnlyShots("fr", true, "_landscape")
class ReadOnlyEnglishTest : ReadOnlyShots("en", false, "_en")
