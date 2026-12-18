package fr.courtillon.onimobile.shots

import app.cash.paparazzi.Snapshot
import androidx.compose.ui.graphics.toArgb
import fr.courtillon.onimobile.ds.DS
import app.cash.paparazzi.SnapshotHandler
import java.awt.Rectangle
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.ceil

/**
 * No rule across a sheet, read off its pixels: a thin line standing out from one flat surface above and under it, across
 * most of the sheet's width, fails the shot; a keycap's socket is no rule, the dished face above it not being flat.
 */
class RuleGuard(private val inner: SnapshotHandler, private val density: Float) : SnapshotHandler {
    override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int): SnapshotHandler.FrameHandler {
        val frames = inner.newFrameHandler(snapshot, frameCount, fps)
        val name = snapshot.name.orEmpty()
        return object : SnapshotHandler.FrameHandler {
            override fun handle(image: BufferedImage) {
                val found = if (sheeted(name)) rules(image, density) else emptyList()
                frames.handle(image)
                if (found.isNotEmpty()) throw AssertionError("$name shows a rule across its sheet at y = ${found.joinToString()}")
            }

            override fun close() = frames.close()
        }
    }

    override fun close() = inner.close()

    companion object {
        /** How far a line's grey stands from the surface either side of it, and how alike those two sides are. */
        const val LEVELS = 6
        /** The share of the sheet's width a line must run to be a rule. */
        const val SPAN = 0.8f
        /** The least width, in dp, of a run of the raised grey that is a sheet; the sheet's edges left out, in dp. */
        const val SHEET = 300f
        const val EDGE = 4f
        /** How far, in dp, the surface either side of a line must lie flat. */
        const val FLAT = 3f
        /** The sheet's grey, `surface`, and how far a pixel may stray from it. */
        private val RAISED = DS.Colour.surface.toArgb() and 0xFF
        private const val NEAR = 2

        /** The shots with a sheet or a dialog's card in them. */
        fun sheeted(name: String) = listOf("editor_sheet", "editor_landscape_sheet", "export_", "home_access", AccentGuard.STOP, "ds_nest", "ds_sheet")
            .any { name.startsWith(it) }

        private fun grey(p: Int) = ((p shr 16 and 0xFF) + (p shr 8 and 0xFF) + (p and 0xFF)) / 3

        private fun raised(p: Int) = listOf(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF).all { abs(it - RAISED) <= NEAR }

        /** The sheet's bounds: the rows whose longest run of the raised grey is a sheet's width, and that run's columns. */
        fun sheet(image: BufferedImage, density: Float): Rectangle? {
            val (w, h) = image.width to image.height
            val least = (SHEET * density).toInt()
            var found: Rectangle? = null
            for (y in 0 until h) {
                var (start, best, bestStart) = Triple(-1, 0, 0)
                for (x in 0..w) {
                    val on = x < w && raised(image.getRGB(x, y))
                    if (on && start < 0) start = x
                    if (!on && start >= 0) {
                        if (x - start > best) {
                            best = x - start
                            bestStart = start
                        }
                        start = -1
                    }
                }
                if (best < least) continue
                found = found?.apply {
                    val (left, right) = minOf(x, bestStart) to maxOf(x + width, bestStart + best)
                    setBounds(left, this.y, right - left, y - this.y + 1)
                } ?: Rectangle(bestStart, y, best, 1)
            }
            return found
        }

        /** The rows where a rule runs across the sheet in `image`, none if it has no sheet. */
        fun rules(image: BufferedImage, density: Float): List<Int> {
            val box = sheet(image, density) ?: return emptyList()
            val greys = image.getRGB(0, 0, image.width, image.height, null, 0, image.width).let { argb -> IntArray(argb.size) { grey(argb[it]) } }
            val edge = ceil(EDGE * density).toInt()
            val thickest = ceil(density).toInt()
            val flat = ceil(FLAT * density).toInt()
            val wide = (SPAN * box.width).toInt()
            val found = mutableListOf<Int>()
            var y = box.y + edge
            while (y < box.y + box.height - edge) {
                val ruled = y - flat >= 0 && (1..thickest).any { t -> y + t + flat <= image.height && run(greys, image.width, box, y, t, flat) >= wide }
                if (ruled) {
                    found += y
                    y += thickest
                }
                y++
            }
            return found
        }

        /** Whether rows `from` until `to` of column `x` lie flat, within `LEVELS` of one another. */
        private fun surface(greys: IntArray, w: Int, x: Int, from: Int, to: Int): Boolean {
            var (low, high) = 255 to 0
            for (row in from until to) {
                val g = greys[row * w + x]
                low = minOf(low, g)
                high = maxOf(high, g)
            }
            return high - low <= LEVELS
        }

        /**
         * The longest run of columns where rows `y` to `y + t - 1` stand out alike from the sheet's grey lying flat `flat`
         * rows above and under them: what lies on the ground beside a floating sheet is no rule across it.
         */
        private fun run(greys: IntArray, w: Int, box: Rectangle, y: Int, t: Int, flat: Int): Int {
            var (best, now) = 0 to 0
            for (x in box.x until box.x + box.width) {
                val above = greys[(y - 1) * w + x]
                val below = greys[(y + t) * w + x]
                val out = (y until y + t).all { row ->
                    val g = greys[row * w + x]
                    abs(g - above) > LEVELS && abs(g - below) > LEVELS && (g > above) == (g > below)
                } && surface(greys, w, x, y - flat, y) && surface(greys, w, x, y + t, y + t + flat) &&
                    abs(above - below) <= LEVELS && abs(above - RAISED) <= LEVELS
                now = if (out) now + 1 else 0
                best = maxOf(best, now)
            }
            return best
        }
    }
}
