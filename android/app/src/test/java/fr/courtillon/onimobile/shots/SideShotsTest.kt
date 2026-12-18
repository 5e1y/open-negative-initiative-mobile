package fr.courtillon.onimobile.shots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import com.android.resources.Density
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.categoryKey
import fr.courtillon.onimobile.roll.id
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.LocalLaidBands
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/** The editor on its side (landscape §13): the rail, the photo over its open control, the effects standing, the strip. */
class SideTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    private val m by lazy { model(paparazzi.context).apply { pick("temperature") } }

    @Test
    fun slider() = paparazzi.snapshot("side_slider") { Screen { EditorScreen(m) } }

    @Test
    fun sliding() = paparazzi.snapshot("side_slider_held") { Screen { EditorScreen(m, sliding = true) } }

    @Test
    fun choice() {
        m.pick("balance")
        paparazzi.snapshot("side_choice") { Screen { EditorScreen(m) } }
    }

    @Test
    fun idle() {
        m.blocks = idleBlocks(true)
        m.pick("flat.amount")
        paparazzi.snapshot("side_idle") { Screen { EditorScreen(m) } }
    }

    @Test
    fun base() {
        m.photo = m.photo?.copy(awaitingBase = true)
        paparazzi.snapshot("side_base") { Screen { EditorScreen(m) } }
    }

    @Test
    fun before() {
        m.comparing = true
        paparazzi.snapshot("side_before") { Screen { EditorScreen(m) } }
    }

    @Test
    fun entry() = paparazzi.snapshot("side_entry") { Screen { EditorScreen(m, entry = "temperature") } }

    @Test
    fun list() = paparazzi.snapshot("side_list") { Screen { EditorScreen(m, listing = "balance") } }

    @Test
    fun menu() = paparazzi.snapshot("side_menu") { Screen { EditorScreen(m, menu = true) } }

    @Test
    fun sections() {
        val couleur = categoryKey(m.blocks.first { it.name == "Couleur" })
        paparazzi.snapshot("side_sections") { Screen { EditorScreen(m, blockOf = couleur) } }
    }

    @Test
    fun export() = paparazzi.snapshot("side_export") { Screen { EditorScreen(m, export = true) } }

    @Test
    fun readOnly() {
        m.readOnly = READ_ONLY
        // The lock enters once the photo has landed, as on the phone.
        m.waiting = null
        paparazzi.snapshot("side_read_only") { Screen { EditorScreen(m) } }
    }

    @Test
    fun waiting() {
        m.blocks = emptyList()
        paparazzi.snapshot("side_waiting") { Screen { EditorScreen(m) } }
    }

    @Test
    fun cutout() = paparazzi.snapshot("side_cutout") { Screen { Cutout { EditorScreen(m) } } }

    /** Nothing moves on its side: every band on the same pixels; the plate on the photo; the ring and the gate on one line. */
    @Test
    fun nothingMoves() {
        val laid = mutableListOf<Map<String, Rect>>()
        fun lay(name: String, setup: RollModel.() -> Unit) {
            m.setup()
            val rects = mutableMapOf<String, Rect>()
            paparazzi.snapshot(name) {
                CompositionLocalProvider(LocalLaidBands provides { k, r -> rects[k] = r }) { Screen { EditorScreen(m) } }
            }
            laid += rects.toMap()
        }
        lay("side_still_first") { pick("temperature") }
        lay("side_still_near") { pick("tint") }
        lay("side_still_far") { pick("shadows") }
        lay("side_still_category") { pick("filtration.red") }
        lay("side_still_idle") { blocks = idleBlocks(true); pick("flat.amount") }
        lay("side_still_base") { blocks = blocks(true); photo = photo?.copy(awaitingBase = true) }
        lay("side_still_undo") {
            photo = photo?.copy(awaitingBase = false)
            undone(this, "temperature")
        }
        lay("side_still_frame") { opened(7) }
        val bands = setOf("rail", "stage", "row", "carousel", "strip")
        val first = laid.first()
        assertTrue("every band told", bands.all { it in first })
        for (rects in laid.drop(1)) assertEquals(first.filterKeys { it in bands }, rects.filterKeys { it in bands })
        val (rail, stage, row) = listOf("rail", "stage", "row").map(first::getValue)
        val (carousel, strip) = listOf("carousel", "strip").map(first::getValue)
        assertTrue("rail left of the stage", rail.right <= stage.left + 0.5f)
        assertTrue("stage over the row", stage.bottom <= row.top + 0.5f)
        assertTrue("row left of the effects", row.right <= carousel.left + 0.5f)
        assertTrue("effects left of the strip", carousel.right <= strip.left + 0.5f)
        assertTrue("ring and gate on one line", abs(carousel.center.y - strip.center.y) <= 1f)
        first["plate"]?.let { plate ->
            assertTrue("the plate on the stage", stage.contains(plate.topLeft) && stage.contains(plate.bottomRight - androidx.compose.ui.geometry.Offset(1f, 1f)))
            assertTrue("the plate off the row", !plate.overlaps(row))
        }
        // No sideways drag within 64 dp of either edge: the row's band starts past the rail and ends before the effects.
        val dp = paparazzi.context.resources.displayMetrics.density
        assertTrue("slider clear of the left edge", row.left >= 64f * dp - 0.5f)
        assertTrue("slider clear of the right edge", strip.right - row.right >= 64f * dp - 0.5f)
    }
}

/** On its side on a small phone, 640 by 360: compact, the capsule tight only with the lock. */
class SideSmallTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr").copy(screenWidth = 1680, screenHeight = 945))

    @After
    fun after() = done()

    @Test
    fun small() {
        val m = model(paparazzi.context).apply { pick("temperature") }
        paparazzi.snapshot("side_small") { Screen { EditorScreen(m, sliding = true) } }
    }

    @Test
    fun stepper() {
        val m = model(paparazzi.context).apply { pick("balance") }
        paparazzi.snapshot("side_small_stepper") { Screen { EditorScreen(m) } }
    }
}

/** On its side on a tablet, 1280 by 800. */
class SideTabletTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr").copy(screenWidth = 2560, screenHeight = 1600, xdpi = 320, ydpi = 320, density = Density.XHIGH))

    @After
    fun after() = done()

    @Test
    fun tablet() {
        val m = model(paparazzi.context).apply { pick("temperature") }
        paparazzi.snapshot("side_tablet") { Screen { EditorScreen(m) } }
    }
}

/** On its side in English, a finger on the slider. */
class SideEnglishTest {
    @get:Rule
    val paparazzi = paparazzi("en", phoneOnItsSide("en"))

    @After
    fun after() = done()

    @Test
    fun slider() {
        val m = model(paparazzi.context, french = false).apply { pick("temperature") }
        paparazzi.snapshot("side_slider_en") { Screen { EditorScreen(m, sliding = true) } }
    }
}

/** On its side at 1.3 and 2.0 times the type. */
class SideFontTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun font13() = scaled(1.3f, "side_font13")

    @Test
    fun font20() = scaled(2f, "side_font20")

    @Test
    fun head20() = scaled(2f, "side_head20", "Conversion")

    private fun scaled(scale: Float, name: String, section: String? = null) {
        paparazzi.unsafeUpdateConfig(phoneOnItsSide("fr").copy(fontScale = scale))
        val m = model(paparazzi.context).apply { pick(section?.let { s -> blocks.first { it.name == s }.controls.first().id() } ?: "temperature") }
        paparazzi.snapshot(name) { Screen { EditorScreen(m) } }
    }
}
