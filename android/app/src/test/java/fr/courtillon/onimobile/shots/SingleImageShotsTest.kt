package fr.courtillon.onimobile.shots

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateMapOf
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.ToolsState
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Whites

/** A colour roll prepared as single images: Prepare's one key, the offer to measure the roll, its conversion. */
class SingleImageShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    /** A colour roll's film step ends on Prepare, no window after it. */
    @Test
    fun prepareSingle() {
        m.step = Step.FILM
        m.allTiles()
        paparazzi.snapshot("prepare_single") { Screen { Inspected { FilmStep(m) } } }
    }

    /** A roll on the generic film, its base answered, its Conversion opened: the offer at the photo's foot. */
    @Test
    fun editorAccuracy() {
        m.photo = m.photo!!.negative(null)
        assertTrue(m.accuracyOffered)
        m.pictures()
        paparazzi.snapshot("editor_accuracy") { Screen { EditorScreen(m, tool = Effect.Conversion, raised = true) } }
    }

    /** Read together, the photo linked: the chain whole, no offer. */
    @Test
    fun editorLinked() {
        m.photo = m.photo!!.negative(true)
        m.pictures()
        paparazzi.snapshot("editor_linked") { Screen { EditorScreen(m, tool = Effect.Conversion, raised = true) } }
    }

    /** A photo put back on its own reading: the chain parted. */
    @Test
    fun editorAlone() {
        m.photo = m.photo!!.negative(false)
        m.pictures()
        paparazzi.snapshot("editor_alone") { Screen { EditorScreen(m, tool = Effect.Conversion, raised = true) } }
    }

    /** A roll laid before on its film's proportions keeps them in the list, the offer dismissed. */
    @Test
    fun editorOnFilm() {
        m.photo = m.photo!!.negative(null).copy(whites = Whites.FILM, conversions = listOf(Whites.FILM) + READ)
        m.dismissAccuracy()
        m.pictures()
        paparazzi.snapshot("editor_conversion_film") { Screen { EditorScreen(m, tool = Effect.Conversion, raised = true) } }
    }

    /** Twin: the same photo just opened, its Conversion shut: nothing over it. */
    @Test
    fun editorOpenedBare() {
        m.photo = m.photo!!.negative(null)
        paparazzi.snapshot("editor_accuracy_shut") { Screen { EditorScreen(m) } }
    }

    /** The offer stands only on the photo whose Conversion a hand opened, and goes with it. */
    @Test
    fun theOfferStandsWhereTheConversionWasOpened() {
        val tools = ToolsState(LazyListState(), mutableStateMapOf())
        assertFalse(tools.offersOn(3))
        tools.onRoll = Effect.Conversion
        tools.convertingOn = 3
        assertTrue(tools.offersOn(3))
        assertFalse(tools.offersOn(4))
        assertFalse(tools.offersOn(null))
        tools.onRoll = null
        assertFalse(tools.offersOn(3))
    }

    /** Twin: measured, dismissed or still asking its base, the roll is offered nothing. */
    @Test
    fun theOfferGoesOnceMeasuredDismissedOrAsked() {
        m.photo = m.photo!!.negative(true)
        assertFalse(m.accuracyOffered)
        m.photo = m.photo!!.copy(linked = null, awaitingBase = true)
        assertFalse(m.accuracyOffered)
        m.photo = m.photo!!.copy(awaitingBase = false)
        assertTrue(m.accuracyOffered)
        m.dismissAccuracy()
        assertFalse(m.accuracyOffered)
    }
}

internal val READ = listOf(Whites.STRAIGHTENED, Whites.CAMPS, Whites.REGARDS, Whites.JURY, Whites.EXTREMES)

/** The photo a colour negative, its whites read, `linked` to its roll as told. */
internal fun Photo.negative(linked: Boolean?) = copy(whites = Whites.CAMPS, conversions = READ, linked = linked)
