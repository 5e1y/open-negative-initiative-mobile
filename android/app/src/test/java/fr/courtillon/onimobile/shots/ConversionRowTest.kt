package fr.courtillon.onimobile.shots

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import fr.courtillon.onimobile.ds.ConversionsStyle
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Whites

/** The open photo as each conversion it offers would lay it, told apart by their light. */
internal fun RollModel.pictures() = picture(photo!!.conversions.withIndex().associate { (i, w) -> w to scene(384, 256, 5, muted = i % 2 == 1) })

private const val SETTLED = 900L
private const val FPS = 20

/** A negative's conversions, each swatch the open photo converted, their whole names under them and the chain over them. */
abstract class ConversionRowShots(private val name: String, device: DeviceConfig) {
    @get:Rule
    val paparazzi = paparazzi("fr", device)

    @After
    fun after() = done()

    protected fun negative(linked: Boolean?, offered: List<Whites> = READ): RollModel =
        model(paparazzi.context).apply { photo = photo!!.negative(linked).copy(conversions = offered) }

    protected fun shot(name: String, m: RollModel) =
        paparazzi.gif(ComposeView(paparazzi.context).apply { setContent { Screen { EditorScreen(m, tool = Effect.Conversion, raised = true) } } }, name, 0, SETTLED, FPS)

    @Test
    fun chosen() = shot("conversions_$name", negative(true).apply { pictures() })
}

class ConversionRowTest : ConversionRowShots("row", phone("fr")) {
    /** A roll laid before on its film's proportions: a fifth to choose from. */
    @Test
    fun onItsFilm() = shot("conversions_film", negative(null, listOf(Whites.FILM) + READ).apply { pictures() })

    /** Opened before the engine drew any: the swatches' ground holds their place. */
    @Test
    fun waiting() = shot("conversions_waiting", negative(false))

    /** A tap lights its conversion before the engine answers, the latest of several alone. */
    @Test
    fun aTapLightsItsConversionAtOnce() {
        val m = negative(null)
        for (w in listOf(Whites.JURY, Whites.REGARDS)) {
            m.convert(w)
            assertEquals(w, m.whitesLit)
        }
        assertEquals(Whites.CAMPS, m.photo?.whites)
        // Twin: another photo opened meanwhile shows its own.
        m.photo = m.photo?.copy(index = 5u, whites = Whites.EXTREMES)
        assertEquals(Whites.EXTREMES, m.whitesLit)
    }

    /** So does a single photo's type, while the photo is read again as it. */
    @Test
    fun aTapLightsItsTypeAtOnce() {
        val m = negative(null).apply { photo = photo!!.copy(laidFilm = Film.MONOCHROME) }
        m.chooseLooseFilm(Film.COLOUR)
        assertEquals(Film.COLOUR, m.kindLit)
        // Twin: another photo opened meanwhile shows its own.
        m.photo = m.photo?.copy(index = 5u)
        assertEquals(Film.MONOCHROME, m.kindLit)
    }

    /** The pictures are the open photo's alone. */
    @Test
    fun anotherPhotoShowsNoneOfThePictures() {
        val m = negative(null)
        val drawn: ImageBitmap = placeholder(4, 4)
        m.picture(mapOf(Whites.CAMPS to drawn))
        assertEquals(drawn, m.picturedOn(Whites.CAMPS))
        assertNull(m.picturedOn(Whites.JURY))
        m.photo = m.photo?.copy(index = 5u)
        assertNull(m.picturedOn(Whites.CAMPS))
    }

    /** Four stand in view on every phone; more than the room holds scroll in squares. */
    @Test
    fun allStandInViewWhereTheRowHasTheRoom() {
        val s = ConversionsStyle
        val four = s.wide(300.dp, 84.dp, 4)
        assertTrue(four * 4 <= 300.dp && four >= 84.dp * s.narrowest)
        assertEquals(84.dp * s.widest, s.wide(700.dp, 84.dp, 4))
        // Twin: five on that phone would be too thin to read.
        assertEquals(84.dp, s.wide(300.dp, 84.dp, 5))
    }
}

class ConversionRowCompactTest : ConversionRowShots("row_compact", phone("fr").copy(screenWidth = 945, screenHeight = 1680))

class ConversionRowLargeTypeTest : ConversionRowShots("row_large_type", phone("fr").copy(fontScale = 2f))

class ConversionRowLandscapeTest : ConversionRowShots("row_landscape", phoneOnItsSide("fr"))
