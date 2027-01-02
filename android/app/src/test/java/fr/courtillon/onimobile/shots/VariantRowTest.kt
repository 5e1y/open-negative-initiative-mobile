package fr.courtillon.onimobile.shots

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.DeviceConfig
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.KINDS
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Tried
import fr.courtillon.onimobile.roll.pictured
import fr.courtillon.onimobile.roll.shortName
import fr.courtillon.onimobile.roll.variants
import fr.courtillon.onimobile.ui.EditorScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Entry
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Idle
import uniffi.oni_mobile_ffi.Key

private const val PAPER = "tone.paper"
private const val VIGNETTE = "vignette"

/** The engine's papers, the house's first, each under its maker. */
private val papers = listOf(
    Entry(null, "ONI Flat", "ONI"),
    Entry("oni-16", "ONI 1.6", "ONI"),
    Entry("frontier-16", "ONI 1.6 Frontier", "ONI"),
    Entry("oni-16-scanner", "ONI 1.6 Scanner", "ONI"),
    Entry("oni-default", "ONI Default", "ONI"),
    Entry("oni-highlights", "ONI Highlights", "ONI"),
    Entry("oni-shadows", "ONI Shadows", "ONI"),
    Entry("fujifilm-crystal-archive-digital-pearl", "Fujifilm Crystal Archive Digital Pearl", "Fujifilm"),
    Entry("fujifilm-crystal-archive-digital-dpii", "Fujifilm Crystal Archive Digital Type DP II", "Fujifilm"),
    Entry("fujifilm-frontier-sp-3000", "Fujifilm Frontier SP-3000", "Fujifilm"),
    Entry("kodak-ektacolor-edge", "Kodak Ektacolor Edge", "Kodak"),
    Entry("kodak-endura-premier", "Kodak Endura Premier", "Kodak"),
    Entry("kodak-endura-premier-metallic", "Kodak Endura Premier Metallic", "Kodak"),
    Entry("kodak-photo-book", "Kodak Photo Book", "Kodak"),
    Entry("kodak-royal-digital", "Kodak Royal Digital", "Kodak"),
)

/** The choice the engine lays as pictures, the paper, `idle` where a photo prints on none, and the vignette, its shape a key beside it. */
internal fun variantBlocks(paper: String? = "fujifilm-crystal-archive-digital-dpii", idle: Boolean = false): List<Block> {
    val print = choice(PAPER, "Papier", papers, paper)
    val circle = Key("effects.vignette-shape", "Cercle", pressed = true, departed = true)
    return listOf(
        Block("Couleur", "Rendu", "RENDU", listOf(if (idle) print.copy(idle = true, idleReason = Idle("Pas sur une diapositive", null)) else print)),
        Block("Couleur", "Effets", "EFFETS", listOf(slider(VIGNETTE, "Vignetage", 0.4f, uniffi.oni_mobile_ffi.Readout(null, "−1,6", "EV", true, "−1,6", false), listOf(circle)))),
    )
}

/** Every setting chosen on the photo's own pictures, open: a single photo's type, its paper. */
abstract class VariantRowShots(private val name: String, device: DeviceConfig) {
    @get:Rule
    val paparazzi = paparazzi("fr", device)

    @After
    fun after() = done()

    protected fun photo(drawn: Boolean = true, idle: Boolean = false): RollModel = model(paparazzi.context).apply {
        folder = apart
        photo = photo!!.negative(null).copy(laidFilm = Film.COLOUR)
        blocks = blocks(true) + variantBlocks(idle = idle)
        if (drawn) variantPictures()
    }

    protected fun shot(state: String, m: RollModel, tool: Effect? = null) =
        paparazzi.gif(ComposeView(paparazzi.context).apply { setContent { Screen { EditorScreen(m, tool = tool, raised = true) } } }, "variants_${name}_$state", 0, 900L, 20)

    @Test
    fun type() = shot("type", photo(), Effect.Kind)

    @Test
    fun paper() = shot("paper", photo().apply { pick(PAPER) })

    /** The vignette's shape is a key beside its slider, never a row of its own. */
    @Test
    fun vignette() = shot("vignette", photo().apply { pick(VIGNETTE) })
}

/** The open photo laid on every variant its settings offer, no engine drawing them. */
internal fun RollModel.variantPictures() {
    fun lay(id: String, keys: List<String?>) = tried.lay(id, keys.withIndex().associate { (i, k) -> k to scene(384, 256, 5, muted = i % 2 == 1) })
    lay(Effect.Kind.key, KINDS.map { it.name })
    for (c in blocks.flatMap { it.controls }) if (c is Control.Choice) lay(c.id, c.options.map { it.key })
}

class VariantRowTest : VariantRowShots("phone", phone("fr")) {
    /** Just opened: the swatches' ground holds the place of what the engine still draws. */
    @Test
    fun waiting() = shot("waiting", photo(drawn = false), Effect.Kind)

    /** Twin: an idle paper says its reason in the row's place. */
    @Test
    fun idle() = shot("idle", photo(idle = true).apply { pick(PAPER) })

    /** Any choice that is live is chosen on pictures; an idle one, a slider and the crop are not. */
    @Test
    fun whatIsChosenOnPictures() {
        fun live(b: List<Block>, id: String) = b.firstNotNullOf { x -> x.controls.firstOrNull { (it as? Control.Choice)?.id == id || (it as? Control.Slider)?.id == id }?.let { Effect.Live(x, it) } }
        val on = variantBlocks()
        assertTrue(listOf(Effect.Kind, Effect.Lab, live(on, PAPER)).all { it.pictured })
        assertFalse(listOf(Effect.Conversion, Effect.Stock, Effect.Crop, live(on, VIGNETTE), live(variantBlocks(idle = true), PAPER)).any { it.pictured })
    }

    /** A maker's name goes from its papers', which would fill the two lines; the house's stays. */
    @Test
    fun aPapersNameLeavesItsMakerOut() {
        val names = variants(variantBlocks().first().controls.first() as Control.Choice).options.map { it.name }
        assertEquals(listOf("ONI Flat", "ONI 1.6"), names.take(2))
        assertEquals("Frontier SP-3000", names[9])
        assertEquals("Flat", shortName("ONI", "ONI Flat"))
    }

    /** The one in hand is drawn first, then its neighbours outward: what is in sight never waits on what is not. */
    @Test
    fun theOneInHandIsDrawnFirstThenItsNeighbours() = runBlocking {
        val asked = mutableListOf<String?>()
        val tried = Tried({ 3 }) { _, _, key -> placeholder(4, 4).also { asked += key } }
        val v = variants(choice(PAPER, "Papier", papers.take(5), "oni-16-scanner"))
        tried.read(v)
        assertEquals(listOf("oni-16-scanner", "frontier-16", "oni-default", "oni-16", null), asked)
        assertTrue(v.options.all { tried.picture(PAPER, it.key) != null } && !tried.drawing)
    }

    /** Another photo opened meanwhile: what was drawn for the last one is not laid, nor the rest asked. */
    @Test
    fun aPhotoLeftTakesNoPicture() = runBlocking {
        var open = 3
        var asked = 0
        val picture: ImageBitmap = placeholder(4, 4)
        val tried = Tried({ open }) { _, _, _ -> asked++; open = 4; picture }
        tried.read(variants(choice(PAPER, "Papier", papers, "oni-default")))
        assertEquals(1, asked)
        assertEquals(null, tried.picture(PAPER, "oni-default"))
    }
}

class VariantRowCompactTest : VariantRowShots("compact", phone("fr").copy(screenWidth = 945, screenHeight = 1680))

class VariantRowLargeTypeTest : VariantRowShots("large_type", phone("fr").copy(fontScale = 2f))

class VariantRowSideTest : VariantRowShots("side", phoneOnItsSide("fr"))
