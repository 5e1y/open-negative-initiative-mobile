package fr.courtillon.onimobile.shots

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.DeviceConfig
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Entry

private const val EDGE = "film.edge"

private val edges = listOf(Entry("none", "Sans", ""), Entry("film", "Film", ""), Entry("white", "Bord blanc", ""), Entry("film-white", "Film et bord blanc", ""))

/** `photo` as the engine lays edge `key` round it, near enough for a picture: the film's margin, its perforations, the white. */
private fun edged(photo: ImageBitmap, key: String): ImageBitmap {
    val mm = minOf(photo.width, photo.height) / 24f
    val film = if ("film" in key) 0.8f * mm else 0f
    val white = if ("white" in key) mm else 0f
    val out = ImageBitmap((photo.width + 2 * (film + white)).toInt(), (photo.height + 2 * (film + white)).toInt())
    val (w, h) = out.width.toFloat() to out.height.toFloat()
    Canvas(out).run {
        fun fill(c: Color, x: Float, y: Float, right: Float, bottom: Float) = drawRect(x, y, right, bottom, Paint().apply { color = c })
        fill(Color.White, 0f, 0f, w, h)
        if (film > 0f) {
            fill(Color(0xFF02030C), white, white, w - white, h - white)
            for (i in 0..7) for (y in listOf(white, h - white - 0.24f * mm)) fill(Color(0xFFBFE8C8), white + (1f + 4.75f * i) * mm, y, white + (3f + 4.75f * i) * mm, y + 0.24f * mm)
        }
        drawImage(photo, Offset(film + white, film + white), Paint())
    }
    return out
}

/** A digital photo's edges, each seen at the photo's own corner, the photo on the stage in the one chosen. */
abstract class EdgeRowShots(private val name: String, device: DeviceConfig) {
    @get:Rule
    val paparazzi = paparazzi("fr", device)

    @After
    fun after() = done()

    protected fun model(size: Size, key: String): RollModel = model(paparazzi.context).digital("kodak-portra400").apply {
        val scene = scene(size.width.toInt(), size.height.toInt(), 5)
        picture = edged(scene, key)
        frame = picture
        blocks = blocks(true) + Block("Couleur", "Pellicule", "PELLICULE", listOf(choice(EDGE, "Bords", edges, key)))
        tried.lay(EDGE, edges.associate { it.key to edged(scene, it.key!!) })
    }

    protected fun shot(state: String, m: RollModel) {
        val open = m.blocks.last().let { Effect.Live(it, it.controls.first()) }
        paparazzi.gif(ComposeView(paparazzi.context).apply { setContent { Screen { EditorScreen(m, tool = open, raised = true) } } }, "edges_${name}_$state", 0, 900L, 20)
    }

    @Test
    fun chosen() = shot("chosen", model(Size(864f, 576f), "film-white"))
}

class EdgeRowTest : EdgeRowShots("phone", phone("fr")) {
    @Test
    fun tall() = shot("tall", model(Size(576f, 864f), "film"))

    /** The edge alone is seen at the photo's corner; twin: a paper is seen over the whole photo. */
    @Test
    fun onlyAnEdgeIsSeenAtTheCorner() {
        val m = model(Size(96f, 64f), "none")
        assertTrue(m.edges(EDGE))
        assertFalse(m.edges("tone.paper"))
    }
}
