package fr.courtillon.onimobile.shots

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.DeviceConfig
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Entry
import uniffi.oni_mobile_ffi.Readout

/** The laboratory as the engine lays it on a negative, `laid` its recipe, none before one is. */
internal fun laboratoryBlock(french: Boolean, laid: String?, silver: Boolean = false): Block {
    val letters = if (silver) "FH" else "ABCDEFGH"
    val options = listOf(Entry(null, if (french) "Aucune" else "None", "")) + letters.map { Entry(it.lowercase(), "$it", "") }
    val name = if (french) "Laboratoire" else "Laboratory"
    val recipe = choice("recipe", if (french) "Recette" else "Recipe", options, laid).copy(atRest = laid == null)
    val amount = slider("amount", if (french) "Quantité" else "Amount", 0.6f, Readout(null, "60", "%", french, "60", false))
    return Block(if (french) "Couleur" else "Colour", name, name.uppercase(), listOfNotNull(recipe, amount.takeIf { laid != null }), laboratory = true)
}

/** The recipes for a ruined negative, each letter over the open photo drawn by it, then the amount of the one laid. */
abstract class LabRowShots(private val name: String, device: DeviceConfig, private val french: Boolean = true) {
    @get:Rule
    val paparazzi = paparazzi(if (french) "fr" else "en", device)

    @After
    fun after() = done()

    protected fun ruined(laid: String?, silver: Boolean = false): RollModel = model(paparazzi.context).apply {
        blocks = blocks(french) + laboratoryBlock(french, laid, silver)
        val c = laboratory!!.recipes
        tried.lay(c, c.options.withIndex().associate { (i, o) -> o.key to scene(384, 256, 5, muted = i % 2 == 1) })
    }

    protected fun shot(name: String, m: RollModel, tool: Effect? = Effect.Lab, dosing: Boolean = false) =
        paparazzi.gif(ComposeView(paparazzi.context).apply { setContent { Screen { EditorScreen(m, tool = tool, raised = tool != null, dosing = dosing) } } }, name, 0, 900L, 20)

    @Test
    fun laid() = shot("lab_$name", ruined("b"))
}

class LabRowTest : LabRowShots("row", phone("fr")) {
    /** Nothing laid: the photo's own conversion is the one ringed. */
    @Test
    fun none() = shot("lab_none", ruined(null))

    /** A second tap on the recipe laid: its amount in the row's place. */
    @Test
    fun amount() = shot("lab_amount", ruined("b"), dosing = true)

    /** Put away with a recipe laid, the flask is marked. */
    @Test
    fun putAway() = shot("lab_marked", ruined("b"), tool = null)

    /** A black and white film is offered what its one layer can take: all stand in view. */
    @Test
    fun silver() = shot("lab_silver", ruined("h", silver = true))

    /** The pictures are the open photo's alone, and go letter by letter as they are drawn. */
    @Test
    fun anotherPhotoShowsNoneOfThePictures() {
        val m = ruined(null)
        val c = m.laboratory!!.recipes
        val drawn: ImageBitmap = placeholder(4, 4)
        m.tried.lay(c, mapOf("a" to drawn))
        assertEquals(drawn, m.tried.picture(c, "a"))
        assertNull(m.tried.picture(c.copy(id = "another"), "a"))
        m.photo = m.photo?.copy(index = 5u)
        assertNull(m.tried.picture(c, "a"))
    }
}

class LabRowCompactTest : LabRowShots("row_compact", phone("fr").copy(screenWidth = 945, screenHeight = 1680))

class LabRowEnglishTest : LabRowShots("row_en", phone("en"), french = false)

class LabRowLargeTypeTest : LabRowShots("row_large_type", phone("fr").copy(fontScale = 2f))

class LabRowLandscapeTest : LabRowShots("row_landscape", phoneOnItsSide("fr")) {
    @Test
    fun amount() = shot("lab_amount_landscape", ruined("b"), dosing = true)
}
