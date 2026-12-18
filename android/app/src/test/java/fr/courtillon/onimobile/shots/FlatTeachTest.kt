package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.FilmStep
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The flat-field taught on Prepare's first step: its note and diagram on each choice, and the sheet Why? opens. */
class FlatTeachTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context, step = Step.FILM) }

    @After
    fun after() = done()

    @Test
    fun flatChosen() = paparazzi.snapshot("prepare_film_flat") { Screen { FilmStep(m) } }

    @Test
    fun noFlat() {
        m.flat = null
        paparazzi.snapshot("prepare_film_flat_none") { Screen { FilmStep(m) } }
    }

    @Test
    fun why() = paparazzi.snapshot("prepare_film_why") { Screen { FilmStep(m, why = true) } }
}

/** On its side the note keeps its words and its key alone: the diagram is on the sheet. */
class FlatTeachLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    private val m by lazy { model(paparazzi.context, step = Step.FILM) }

    @After
    fun after() = done()

    @Test
    fun landscape() = paparazzi.snapshot("prepare_film_landscape") { Screen { FilmStep(m) } }
}

/** At large type the diagram goes under the note's words. */
class FlatTeachLargeTypeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(fontScale = 1.3f))

    private val m by lazy { model(paparazzi.context, step = Step.FILM) }

    @After
    fun after() = done()

    @Test
    fun largeType() = paparazzi.snapshot("prepare_film_font13") { Screen { FilmStep(m) } }
}
