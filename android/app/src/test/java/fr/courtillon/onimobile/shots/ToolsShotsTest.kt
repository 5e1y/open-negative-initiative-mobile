package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.MenuRow
import fr.courtillon.onimobile.ds.MenuStyle
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.categoryKey
import fr.courtillon.onimobile.roll.effects
import fr.courtillon.onimobile.roll.ordered
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.LocalLaidBands
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Window

/** Where the engine would lay the open photo, in its stage's pixels: read again off a shot if the stage changes. */
private val PLACED = Displayed(Bounds(0.0, 443.0, 1036.0, 1134.0), Bounds(0.0, 0.0, 1036.0, 1577.0), 0.17, 0.17, true, 6000.0, 4000.0, 0u, false, 4.0)

/** The editor's tools (one row) in their states, on the reference phone. */
class ToolsShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    private fun shot(name: String, blockOf: String? = null, tool: Effect? = null) =
        paparazzi.snapshot(name) { Screen { EditorScreen(m, blockOf = blockOf, tool = tool) } }

    /** The open photo laid where the engine would, so what stands over it is drawn. */
    private fun placed() {
        m.displayed = PLACED
        m.waiting = null
    }

    /** Couleur › Température, off its rest: the ring on its tile, ↺ live. */
    @Test
    fun slider() {
        m.pick("temperature")
        shot("tools_slider")
    }

    /** Contraste at its prepared value: ↺ `inkOff`, the value in `ink2`. */
    @Test
    fun sliderAtRest() {
        m.pick("contrast")
        shot("tools_slider_at_rest")
    }

    /** Exposition with its Auto key latched on the zone's line. */
    @Test
    fun sliderAuto() {
        m.blocks = m.blocks.map { b ->
            b.copy(controls = b.controls.map { c -> if (c is Control.Slider && c.id == "exposure") c.copy(keys = listOf(Key("auto_exposure", "Auto", true, true))) else c })
        }
        m.pick("exposure")
        shot("tools_slider_auto")
    }

    /** An amount resting at its track's low end (Saturation laid at 60 %): the flat fill from the left, no ruler. */
    @Test
    fun sliderAmount() {
        m.blocks = m.blocks.map { b ->
            b.copy(controls = b.controls.map { c -> if (c is Control.Slider && c.id == "saturation") c.copy(rest = 0f, notches = listOf(), position = 0.6f) else c })
        }
        m.pick("saturation")
        shot("tools_slider_amount")
    }

    /** A slider on notches alone (a film effect of a digital photo): its steps as dots, the one stood on a pill. */
    @Test
    fun sliderSteps() {
        m.blocks = m.blocks.map { b ->
            b.copy(controls = b.controls.map { c -> if (c is Control.Slider && c.id == "saturation") c.copy(rest = 0.25f, notches = listOf(0f, 0.25f, 0.5f, 0.75f, 1f), position = 0.75f) else c })
        }
        m.pick("saturation")
        shot("tools_slider_steps")
    }

    /** A menu row whose trailing section name is long: the name under the row's own words, both whole. */
    @Test
    fun menuLongTrailing() {
        paparazzi.snapshot("tools_menu_long_trailing") {
            Screen { Column(Modifier.width(MenuStyle.widest)) { MenuRow("Revenir aux réglages préparés", Icons.restore, trailing = "Photo de la lumière seule") {} } }
        }
    }

    /** A choice of three: one row of tabs. */
    @Test
    fun tabs() {
        m.pick("profile")
        shot("tools_tabs")
    }

    /** Balance's five keys, one row at 411. */
    @Test
    fun keys() {
        m.pick("balance")
        shot("tools_keys")
    }

    /** The switch and its state word. */
    @Test
    fun switch() {
        m.pick("camera_matrix")
        shot("tools_switch")
    }

    /** A film stock of more than twenty in groups: the stepper. */
    @Test
    fun stepper() {
        m.blocks = listOf(stockBlock(true)) + m.blocks
        m.pick("film.stock")
        shot("tools_stepper")
    }

    /** A choice too long for tabs: the wheel, on the current stock. */
    @Test
    fun wheel() {
        // A photo's own choice too long for tabs: the stock's list stands for it.
        m.blocks = listOf(stockBlock(true).copy(roll = false)) + m.blocks
        m.pick("film.stock")
        shot("tools_wheel")
    }

    /** An idle slider beside live ones: its reason and Préparer à nouveau. */
    @Test
    fun idle() {
        m.blocks = idleBlocks(true)
        m.pick("flat.falloff")
        shot("tools_idle")
    }

    /** The flat-field block idle as a whole: one flat tile, its category kept. */
    @Test
    fun idleBlock() {
        m.blocks = idleBlocks(true)
        m.pick("flat.amount")
        shot("tools_idle_block")
    }

    /** The measuring window shown over a single photo: its row, its key held. */
    @Test
    fun window() {
        m.photo = m.photo?.copy(window = Window(0.05, 0.07, 0.9, 0.86))
        m.windowShown = true
        placed()
        shot("tools_window", tool = Effect.Frame)
        // Twin: another swatch open, the window stays.
        shot("tools_window_kept")
    }

    /** The film base asked: the black's point on the photo, its tool held, no swatch ringed. */
    @Test
    fun base() {
        m.photo = m.photo?.copy(awaitingBase = true)
        placed()
        shot("tools_base")
    }

    /** A finger picking the film base. */
    @Test
    fun basePicking() {
        m.photo = m.photo?.copy(awaitingBase = true)
        m.picking = true
        shot("tools_base_picking")
    }

    /** The row toward its far end: a late section open. */
    @Test
    fun farCategory() {
        m.pick("shadows")
        shot("tools_far_category")
    }

    /** Couleur's item held: its block's menu docked at the foot, its reset. */
    @Test
    fun blockMenu() {
        m.pick("saturation")
        shot("tools_block_menu", blockOf = categoryKey(m.blocks.first { it.name == "Couleur" }))
    }

    /** The Pellicule block open on its stock: the canister under the ring, the rangefinder beside it. */
    @Test
    fun film() {
        m.blocks = listOf(stockBlock(true)) + m.blocks
        m.pick("film.stock")
        shot("tools_film")
    }

    /** A roll-wide effect open at the row's far sections, the flat-field block idle among them with its lock. */
    @Test
    fun rollTab() {
        m.blocks = idleBlocks(true)
        m.pick("filtration.red")
        shot("tools_roll_tab")
    }

    /** The live effects in the row's order, the sections' first ones marked. */
    private fun row(): List<Effect.Live> = effects(ordered(m.blocks), false).filterIsInstance<Effect.Live>()

    /** The row at its start: the first effect under the ring, the row's left half empty ground. */
    @Test
    fun rowStart() {
        m.pick(row().first().key)
        shot("tools_row_start")
    }

    /** The row at a section's boundary: the second section's first effect open, the first section dim before the divider. */
    @Test
    fun rowBoundary() {
        val live = row()
        m.pick(live.first { it.category != live.first().category }.key)
        shot("tools_row_boundary")
    }

    /** The row at its end: the last effect under the ring. */
    @Test
    fun rowEnd() {
        m.pick(row().last().key)
        shot("tools_row_end")
    }

    /** A restored roll before its blocks: the bands kept, empty. */
    @Test
    fun waiting() {
        m.blocks = emptyList()
        shot("tools_waiting")
    }

    /**
     * Nothing moves: opening a near and a far tile, a category, an idle effect, the base asked, an undo and another
     * frame leave the stage and every band of the tools on the very same pixels.
     */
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
        lay("tools_still_first") { pick("temperature") }
        lay("tools_still_near") { pick("tint") }
        lay("tools_still_far") { pick("shadows") }
        lay("tools_still_category") { pick("filtration.red") }
        lay("tools_still_idle") { blocks = idleBlocks(true); pick("flat.amount") }
        lay("tools_still_base") { blocks = blocks(true); photo = photo?.copy(awaitingBase = true) }
        lay("tools_still_asked") { photo = photo?.copy(awaitingBase = true); baseShown(folder!!); }
        lay("tools_still_window") { photo = photo?.copy(awaitingBase = false, window = Window(0.05, 0.07, 0.9, 0.86)); windowShown = true }
        lay("tools_still_undo") {
            photo = photo?.copy(awaitingBase = false)
            undone(this, "temperature")
        }
        lay("tools_still_frame") { opened(7) }
        val first = laid.first()
        assertTrue("every band told", setOf("stage", "toolbar", "zone", "carousel").all { it in first })
        for (rects in laid.drop(1)) assertEquals(first, rects)
        // No strip (r24): the effects are the bottom-most band, the control over them, the stage over both.
        val (stage, zone, carousel) = listOf("stage", "zone", "carousel").map(first::getValue)
        assertTrue("effects at the foot", first.filterKeys { it != "carousel" }.values.all { it.bottom <= carousel.top + 0.5f })
        assertTrue("control over the effects", zone.bottom <= carousel.top + 0.5f)
        assertTrue("stage over the tools", stage.bottom <= first.getValue("toolbar").top + 0.5f && first.getValue("toolbar").bottom <= zone.top + 0.5f)
    }
}

/** The tools on a small phone, 360 by 640: the compact anatomy; Balance there is the stepper. */
class ToolsCompactTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenWidth = 945, screenHeight = 1680))

    @After
    fun after() = done()

    @Test
    fun compact() {
        val m = model(paparazzi.context)
        m.pick("temperature")
        paparazzi.snapshot("tools_compact") { Screen { EditorScreen(m) } }
    }

    @Test
    fun keysNarrow() {
        val m = model(paparazzi.context)
        m.pick("balance")
        paparazzi.snapshot("tools_keys_narrow") { Screen { EditorScreen(m) } }
    }
}

/** The tools in English. */
class ToolsEnglishTest {
    @get:Rule
    val paparazzi = paparazzi("en")

    @After
    fun after() = done()

    @Test
    fun slider() {
        val m = model(paparazzi.context, french = false)
        m.pick("temperature")
        paparazzi.snapshot("tools_slider_en") { Screen { EditorScreen(m) } }
    }
}

/** The tools at the foot of the column, on a phone on its side. */
class ToolsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun landscape() {
        val m = model(paparazzi.context)
        m.pick("temperature")
        paparazzi.snapshot("tools_landscape") { Screen { EditorScreen(m) } }
    }
}

/** The tools at 1.3 times the type. */
class ToolsFont13Test {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(fontScale = 1.3f))

    @After
    fun after() = done()

    @Test
    fun font() {
        val m = model(paparazzi.context)
        m.pick("temperature")
        paparazzi.snapshot("tools_font_13") { Screen { EditorScreen(m) } }
    }
}

/** The tools at twice the type, on the reference phone and on the small one. */
class ToolsFont20Test {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(fontScale = 2f))

    @After
    fun after() = done()

    @Test
    fun font() {
        val m = model(paparazzi.context)
        m.pick("temperature")
        paparazzi.snapshot("tools_font_20") { Screen { EditorScreen(m) } }
    }
}

class ToolsFont20CompactTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenWidth = 945, screenHeight = 1680, fontScale = 2f))

    @After
    fun after() = done()

    @Test
    fun font() {
        val m = model(paparazzi.context)
        m.pick("balance")
        paparazzi.snapshot("tools_font_20_compact") { Screen { EditorScreen(m) } }
    }
}
