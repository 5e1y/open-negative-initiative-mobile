package fr.courtillon.onimobile.shots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.DustSaid
import fr.courtillon.onimobile.roll.Followed
import fr.courtillon.onimobile.roll.Healing
import fr.courtillon.onimobile.roll.Taking
import fr.courtillon.onimobile.roll.categoryKey
import fr.courtillon.onimobile.roll.effects
import fr.courtillon.onimobile.roll.ordered
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.LocalLaidBands
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.runtime.withFrameNanos
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Window

/** Where the engine would lay the open photo, in its stage's pixels: read again off a shot if the stage changes. */
private val PLACED = Displayed(Bounds(0.0, 443.0, 1036.0, 1134.0), Bounds(0.0, 0.0, 1036.0, 1577.0), 0.17, 0.17, true, 6000.0, 4000.0, 0u, false, 4.0)

/** Where a passage is caught on its way, in ms, and the frames drawn a second meanwhile. */
private const val MIDWAY = 160L
private const val FRAMES = 50

/** The editor's one tier in its states, on the reference phone: the effects' row, or the one open in its place. */
class ToolsShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    private fun shot(name: String, blockOf: String? = null, tool: Effect? = null, raised: Boolean? = true) =
        paparazzi.snapshot(name) { Screen { EditorScreen(m, blockOf = blockOf, tool = tool, raised = raised) } }

    /** The effects' row alone. */
    private fun row(name: String, blockOf: String? = null) = shot(name, blockOf, raised = null)

    /** The open photo laid where the engine would, so what stands over it is drawn. */
    private fun placed() {
        m.displayed = PLACED
        m.waiting = null
    }

    /** Saturation off its rest, open in the row's place: Back, its name, its value. */
    @Test
    fun slider() {
        m.pick("saturation")
        shot("tools_slider")
    }

    /** Contraste at its prepared value: ↺ `inkOff`, the value in `ink2`. */
    @Test
    fun sliderAtRest() {
        m.pick("contrast")
        shot("tools_slider_at_rest")
    }

    /** Exposition with its Auto key beside it in Done's shape, laid then not. */
    @Test
    fun sliderAuto() {
        keyed(m, true)
        shot("tools_slider_auto")
        keyed(m, false)
        shot("tools_slider_auto_off")
    }

    /** The angle, its quarter turn beside it. */
    @Test
    fun straighten() {
        m.blocks += Block("Crop", "Angle", "ANGLE", (m.blocks.flatMap { it.controls }.first { it is Control.Slider && it.id == "contrast" } as Control.Slider).let { listOf(it.copy(id = "angle", keys = emptyList(), readout = it.readout.copy(unit = "°"))) }, frame = true)
        m.pick(Effect.Geometry(false).key)
        shot("tools_straighten")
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

    /** Couleur: the square, its keys beside it, Back among them. */
    @Test
    fun square() {
        m.pick(FIELD)
        shot("tools_square")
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
        m.pick("saturation")
        shot("tools_window_kept")
    }

    /** The film base asked: the black's point on the photo, its tool held, no swatch ringed. */
    @Test
    fun base() {
        m.photo = m.photo?.copy(awaitingBase = true)
        placed()
        shot("tools_base")
        // Twin: the base known, nothing to skip.
        m.photo = m.photo?.copy(awaitingBase = false)
        shot("tools_base_known", tool = Effect.Base)
    }

    /** The dust's tool from its search to its end: the light and the cases coming, the key asking, one left out, all gone, a photo that holds none. */
    @Test
    fun dust() {
        placed()
        val drawn = { name: String, then: () -> Unit ->
            // Left by the shot before, the tool is taken up again.
            then()
            shot("tools_dust_$name", tool = Effect.Dust)
        }
        drawn("search") { dusted(m, share = 0.55f, found = 2) }
        drawn("asks") { dusted(m) }
        drawn("kept") { dusted(m, kept = setOf(1)) }
        drawn("none_checked") { dusted(m, kept = setOf(0, 1, 2, 3)) }
        drawn("taking") { dusted(m, gone = setOf(0)); m.dusting.taking = Taking(1, 4) }
        drawn("gone") { dusted(m, gone = setOf(0, 1, 2, 3)); m.dusting.said = DustSaid.Taken(4) }
        drawn("clean") { dusted(m, found = 0); m.dusting.said = DustSaid.Clean }
        drawn("before") { dusted(m, gone = setOf(0, 1, 2, 3)); m.dusting.before = true }
        drawn("stroke") {
            dusted(m, gone = setOf(0, 1, 2, 3))
            val stroke = Healing(List(20) { Offset(0.3f + it * 0.012f, 0.4f + it * it * 0.0006f) }, 0.007f)
            m.dusting.lay(stroke)
            m.dusting.followed = Followed(Offset(560f, 900f), stroke.points.last(), picture = magnified(360, dusty = true))
        }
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
        row("tools_far_category")
    }

    /** Couleur's item held: its block's menu grown from it, its reset. */
    @Test
    fun blockMenu() {
        m.pick("saturation")
        row("tools_block_menu", blockOf = categoryKey(m.blocks.first { it.name == "Couleur" }))
    }

    /** On its way open: its swatch growing into the face, the others parting from it. */
    @Test
    fun opening() = passage("tools_opening", "saturation", opens = true)

    /** On its way open with a key beside it, which comes as the face takes its place. */
    @Test
    fun autoOpening() {
        keyed(m, true)
        passage("tools_auto_opening", "exposure", opens = true)
    }

    /** On its way back: the face drawn into its swatch, the row under the finger again. */
    @Test
    fun closing() = passage("tools_closing", "saturation", opens = false)

    /** The square on its way open, the photo giving it its room. */
    @Test
    fun squareOpening() = passage("tools_square_opening", FIELD, opens = true)

    @Test
    fun squareClosing() = passage("tools_square_closing", FIELD, opens = false)

    private fun passage(name: String, effect: String, opens: Boolean) {
        m.pick(effect)
        paparazzi.gif(ComposeView(paparazzi.context).apply {
            setContent {
                var raised by remember { mutableStateOf(!opens) }
                LaunchedEffect(Unit) {
                    repeat(2) { withFrameNanos {} }
                    raised = opens
                }
                Screen { EditorScreen(m, raised = raised) }
            }
        }, name, 0, MIDWAY, FRAMES)
    }

    /** A roll-wide effect open at the row's far sections, the flat-field block idle among them with its lock. */
    @Test
    fun rollTab() {
        m.blocks = idleBlocks(true)
        m.pick("filtration.red")
        row("tools_roll_tab")
    }

    /** The live effects in the row's order, the sections' first ones marked. */
    private fun live(): List<Effect.Live> = effects(ordered(m.blocks), false).filterIsInstance<Effect.Live>()

    /** The row at its start: the first effect under the ring, the row's left half empty ground. */
    @Test
    fun rowStart() {
        m.pick(live().first().key)
        row("tools_row_start")
    }

    /** The row at a section's boundary: the second section's first effect open, the first section dim before the divider. */
    @Test
    fun rowBoundary() {
        val live = live()
        m.pick(live.first { it.category != live.first().category }.key)
        row("tools_row_boundary")
    }

    /** The row at its end: the last effect under the ring. */
    @Test
    fun rowEnd() {
        m.pick(live().last().key)
        row("tools_row_end")
    }

    /** A restored roll before its blocks: the bands kept, empty. */
    @Test
    fun waiting() {
        m.blocks = emptyList()
        row("tools_waiting")
    }

    /**
     * Nothing moves: the row alone, a control open in its place, an idle effect, the base asked, an undo and another frame
     * leave the stage and the tier on the very same pixels. The square alone gives the tier more, all of it the stage's.
     */
    @Test
    fun nothingMoves() {
        val laid = mutableListOf<Map<String, Rect>>()
        fun lay(name: String, raised: Boolean? = true, setup: RollModel.() -> Unit) {
            m.setup()
            val rects = mutableMapOf<String, Rect>()
            paparazzi.snapshot(name) {
                CompositionLocalProvider(LocalLaidBands provides { k, r -> rects[k] = r }) { Screen { EditorScreen(m, raised = raised) } }
            }
            laid += rects.toMap()
        }
        lay("tools_still_row", raised = null) { pick("saturation") }
        lay("tools_still_first") { pick("saturation") }
        lay("tools_still_near") { pick("exposure") }
        lay("tools_still_far") { pick("shadows") }
        lay("tools_still_category") { pick("highlights") }
        lay("tools_still_idle") { blocks = idleBlocks(true); pick("flat.amount") }
        lay("tools_still_base") { blocks = blocks(true); pick("saturation"); photo = photo?.copy(awaitingBase = true) }
        lay("tools_still_asked") { photo = photo?.copy(awaitingBase = true); baseShown(folder!!); }
        lay("tools_still_window") { photo = photo?.copy(awaitingBase = false, window = Window(0.05, 0.07, 0.9, 0.86)); windowShown = true }
        lay("tools_still_undo") {
            photo = photo?.copy(awaitingBase = false)
            undone(this, "saturation")
        }
        lay("tools_still_frame") { opened(7) }
        val first = laid.first()
        assertTrue("every band told", setOf("stage", "toolbar", "carousel").all { it in first })
        for (rects in laid.drop(1)) assertEquals(first, rects - "deck")
        // One tier: the effects at the foot, the tools on the photo over them, the stage over both.
        val (stage, toolbar, carousel) = listOf("stage", "toolbar", "carousel").map(first::getValue)
        assertTrue("effects at the foot", toolbar.bottom <= carousel.top + 0.5f)
        assertTrue("stage over the tools", stage.bottom <= toolbar.top + 0.5f)
        // Twin: the square, taller than the row, takes its room from the stage alone.
        lay("tools_still_square") { pick(FIELD) }
        val opened = laid.last()
        assertEquals(carousel, opened.getValue("carousel"))
        assertEquals(stage.top, opened.getValue("stage").top)
        assertTrue("the stage gives the square its room", opened.getValue("stage").bottom < stage.bottom - 1f)
    }
}

/** The tools on a small phone, 360 by 640: the compact anatomy, the square at its least. */
class ToolsCompactTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenWidth = 945, screenHeight = 1680))

    @After
    fun after() = done()

    @Test
    fun compact() {
        val m = model(paparazzi.context)
        m.pick("saturation")
        paparazzi.snapshot("tools_compact") { Screen { EditorScreen(m, raised = true) } }
    }

    @Test
    fun squareNarrow() {
        val m = model(paparazzi.context)
        m.pick(FIELD)
        paparazzi.snapshot("tools_square_narrow") { Screen { EditorScreen(m, raised = true) } }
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
        m.pick("saturation")
        paparazzi.snapshot("tools_slider_en") { Screen { EditorScreen(m, raised = true) } }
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
        m.pick("saturation")
        paparazzi.snapshot("tools_landscape") { Screen { EditorScreen(m, raised = true) } }
    }

    @Test
    fun auto() {
        val m = model(paparazzi.context)
        keyed(m, true)
        paparazzi.snapshot("tools_landscape_auto") { Screen { EditorScreen(m, raised = true) } }
    }

    /** The base asked: no Done on this side, its check stands with its keys. */
    @Test
    fun base() {
        val m = model(paparazzi.context)
        m.photo = m.photo?.copy(awaitingBase = true)
        paparazzi.snapshot("tools_landscape_base") { Screen { EditorScreen(m, raised = true, tool = Effect.Base) } }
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
        m.pick("saturation")
        paparazzi.snapshot("tools_font_13") { Screen { EditorScreen(m, raised = true) } }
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
        m.pick("saturation")
        paparazzi.snapshot("tools_font_20") { Screen { EditorScreen(m, raised = true) } }
    }

    @Test
    fun auto() {
        val m = model(paparazzi.context)
        keyed(m, true)
        paparazzi.snapshot("tools_font_20_auto") { Screen { EditorScreen(m, raised = true) } }
    }

    /** The dust's key keeps its words whole. */
    @Test
    fun dust() {
        val m = model(paparazzi.context)
        dusted(m)
        m.displayed = PLACED
        m.waiting = null
        paparazzi.snapshot("tools_font_20_dust") { Screen { EditorScreen(m, raised = true, tool = Effect.Dust) } }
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
        m.pick(FIELD)
        paparazzi.snapshot("tools_square_font_20_compact") { Screen { EditorScreen(m, raised = true) } }
    }
}

/** Exposition open with an Auto key, `laid` or not. */
private fun keyed(m: RollModel, laid: Boolean) {
    m.blocks = m.blocks.map { b ->
        b.copy(controls = b.controls.map { c -> if (c is Control.Slider && c.id == "exposure") c.copy(keys = listOf(Key("auto_exposure", "Auto", laid, true))) else c })
    }
    m.pick("exposure")
}
