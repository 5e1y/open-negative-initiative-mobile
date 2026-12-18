package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot as State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Glyph
import fr.courtillon.onimobile.ds.Held
import fr.courtillon.onimobile.ds.HoldCaption
import fr.courtillon.onimobile.ds.IconButton
import fr.courtillon.onimobile.ds.IconStyle
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.RotateGlyph
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage

/** The family's glyphs in a key's idle ink, in the order the bar lays them, then the rest. */
private val family = listOf(
    Icons.arrowLeft, Icons.undo, Icons.redo, Icons.rotate, Icons.mirror, Icons.sliders, Icons.export,
    Icons.share, Icons.reset, Icons.check, Icons.cross, Icons.chevronLeft, Icons.chevronRight,
)

/**
 * Every glyph at its size and at twice it, Rotate's frame at each quarter, Mirror plain and flipped, then the key bare,
 * held, lit, lit and held, and refusing, and a held key's caption under it.
 */
@Composable
private fun GlyphSheet() {
    val idle = { DS.Colour.ink2 }
    val twice = Modifier.graphicsLayer {
        scaleX = 2f
        scaleY = 2f
    }
    Column(Modifier.padding(DS.Space.l), verticalArrangement = Arrangement.spacedBy(DS.Space.l)) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs), verticalAlignment = Alignment.CenterVertically) {
            for (g in family) Glyph(g, ink = idle)
        }
        for (some in family.chunked(7)) Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            for (g in some) Box(Modifier.size(IconStyle.side * 2), contentAlignment = Alignment.Center) { Glyph(g, twice, idle) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.l), verticalAlignment = Alignment.CenterVertically) {
            for (quarter in 0..3) RotateGlyph({ quarter * 90f })
            Glyph(Icons.mirror, ink = idle)
            Glyph(Icons.mirror, Modifier.graphicsLayer { scaleX = -1f }, idle)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.l)) {
            for (quarter in 0..3) Box(Modifier.size(IconStyle.side * 2), contentAlignment = Alignment.Center) { RotateGlyph({ quarter * 90f }, twice) }
            Box(Modifier.size(IconStyle.side * 2), contentAlignment = Alignment.Center) { Glyph(Icons.mirror, twice, idle) }
            Box(Modifier.size(IconStyle.side * 2), contentAlignment = Alignment.Center) {
                Glyph(Icons.mirror, Modifier.graphicsLayer {
                    scaleX = -2f
                    scaleY = 2f
                }, idle)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs), verticalAlignment = Alignment.CenterVertically) {
            val turned: @Composable (() -> Color) -> Unit = { ink -> RotateGlyph({ 90f }, ink = ink) }
            IconButton(Icons.rotate, "bare", size = ButtonSize.SMALL) {}
            IconButton(Icons.rotate, "held", size = ButtonSize.SMALL, interaction = remember { Held() }) {}
            IconButton("lit", turned, size = ButtonSize.SMALL, lit = true) {}
            IconButton("lit and held", turned, size = ButtonSize.SMALL, lit = true, interaction = remember { Held() }) {}
            IconButton(Icons.undo, "refusing", size = ButtonSize.SMALL, enabled = false) {}
            Box(Modifier.size(DS.Touch.target), contentAlignment = Alignment.Center) {
                Glyph(Icons.mirror, ink = idle)
                HoldCaption("Miroir", shown = true)
            }
        }
    }
}

/** A photo turned a quarter and flipped, as its sidecar holds it. */
private fun turnedModel(m: RollModel) = m.apply { photo = photo!!.copy(quarterTurns = 1u, mirrored = true) }

/** The glyph family and a bar key's states, kept once a held finger has sunk its keys: the run's last frame alone. */
class BarGlyphSheetTest : SnapshotHandler {
    private val inner = AccentGuard.around(phone("fr").density.dpiValue / 160f)

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        maxPercentDifference = 0.0,
        snapshotHandler = this,
        useDeviceResolution = true,
    )

    @Test
    fun dsGlyphs() {
        val view = ComposeView(paparazzi.context).apply { setContent { Screen { GlyphSheet() } } }
        paparazzi.gif(view, "ds_glyphs", 0, 1000, 10)
    }

    override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int): SnapshotHandler.FrameHandler {
        val frame = inner.newFrameHandler(snapshot, 1, -1)
        var left = frameCount
        return object : SnapshotHandler.FrameHandler {
            override fun handle(image: BufferedImage) {
                if (--left == 0) frame.handle(image)
            }

            override fun close() = frame.close()
        }
    }

    override fun close() = inner.close()
}

/** The editor on a photo no longer as scanned: Rotate and Mirror lit, Export still the one blue. */
class BarGlyphsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun editorRotated() {
        val m = turnedModel(model(paparazzi.context))
        paparazzi.snapshot("editor_rotated") { Screen { EditorScreen(m) } }
    }
}

/** The same photo on a phone on its side: the rail's Rotate and Mirror lit. */
class BarGlyphsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun editorRotated() {
        val m = turnedModel(model(paparazzi.context))
        paparazzi.snapshot("editor_rotated_landscape") { Screen { EditorScreen(m) } }
    }
}

/** The bar's keys say what they hold: Rotate the photo's turn, Mirror its flip, a history key what there is none of. */
class BarKeyStatesTest {
    private val frames = EachFrame()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("en"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = frames,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    private var root: RootForTest? = null

    /** The editor in English on `m`, its frames run for half a second, `each` called on every frame with its index. */
    private fun run(m: RollModel, menu: Boolean = false, each: (Int) -> Unit) {
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                root = LocalView.current as RootForTest
                Screen { EditorScreen(m, menu = menu) }
            }
        }
        frames.each = each
        paparazzi.gif(view, "bar_key_states", 0, 500, 10)
    }

    private fun nodes(): List<SemanticsNode> {
        val all = mutableListOf<SemanticsNode>()
        fun walk(n: SemanticsNode) {
            all += n
            n.children.forEach(::walk)
        }
        walk(root!!.semanticsOwner.unmergedRootSemanticsNode)
        return all
    }

    /** The one key whose name begins with `name`. */
    private fun named(name: String) = nodes().single { n -> n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith(name) } }

    private fun state(name: String) = named(name).config.getOrNull(SemanticsProperties.StateDescription)

    @Test
    fun rotateAndMirrorSayHowThePhotoLies() {
        val m = model(paparazzi.context, french = false)
        val said = mutableListOf<Pair<String?, String?>>()
        run(m, menu = true) { frame ->
            said += state("Rotate") to state("Mirror")
            if (frame == 1) {
                m.photo = m.photo!!.copy(quarterTurns = 3u, mirrored = true)
                State.sendApplyNotifications()
            }
        }
        assertEquals("0°" to "No", said.first())
        assertEquals("270°" to "Yes", said.last())
    }

    @Test
    fun aHistoryKeyThatCannotActSaysSoAndRefuses() {
        val m = model(paparazzi.context, french = false)
        var undo: String? = "unread"
        var redo: String? = null
        var refused = false
        run(m) { frame ->
            if (frame != 0) return@run
            undo = state("Undo")
            redo = state("Redo")
            val key = named("Redo")
            refused = SemanticsProperties.Disabled in key.config && key.config[SemanticsActions.OnClick].action!!.invoke()
        }
        // The fixture's photo can undo and has nothing to redo.
        assertEquals(null, undo)
        assertEquals(null, redo)
        assertTrue("the Redo key is not told disabled", refused)
    }
}

/** A handler that writes nothing and hands each frame's index to `each`, so a test acts between frames. */
private class EachFrame : SnapshotHandler {
    var each: (Int) -> Unit = {}

    override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int) = object : SnapshotHandler.FrameHandler {
        private var at = 0

        override fun handle(image: BufferedImage) = each(at++)

        override fun close() {}
    }

    override fun close() {}
}
