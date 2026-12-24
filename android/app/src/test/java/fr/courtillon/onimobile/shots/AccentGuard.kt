package fr.courtillon.onimobile.shots

import app.cash.paparazzi.HtmlReportWriter
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import app.cash.paparazzi.SnapshotVerifier
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.SPECIMEN_ACCENTS
import java.awt.Rectangle
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.ceil

/**
 * The accent budget read as a reviewer sees it: every shot's pixels in the accent, joined into regions, each
 * region of at least `AREA` dp² one accent. A screen state shows at most one; Preparing running none, its finale held one.
 */
class AccentGuard(private val inner: SnapshotHandler, private val density: Float) : SnapshotHandler {
    override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int): SnapshotHandler.FrameHandler {
        val frames = inner.newFrameHandler(snapshot, frameCount, fps)
        return object : SnapshotHandler.FrameHandler {
            override fun handle(image: BufferedImage) {
                val over = overBudget(snapshot.name.orEmpty(), image, density)
                frames.handle(image)
                if (over != null) throw AssertionError(over)
            }

            override fun close() = frames.close()
        }
    }

    override fun close() = inner.close()

    companion object {
        /** How far a pixel's green and blue may lie, in levels, from the accent dimmed to its red: a grey lies 6 off or more. */
        const val REACH = 3f
        /** The darkest the accent still reads as itself, as a share of it: under this a warm grey and a grey are one. */
        const val DIMMEST = 0.4f
        const val AREA = 64f

        /** The handler Paparazzi would pick itself: the verifier under `verifyPaparazzi`, else the report. */
        fun around(density: Float): AccentGuard {
            val verifying = System.getProperty("paparazzi.test.verify")?.toBoolean() == true
            return AccentGuard(if (verifying) SnapshotVerifier(0.0) else HtmlReportWriter(), density)
        }

        /** The accents a shot may show: Preparing running none, the specimen its accent key's states, every other state one. */
        fun budget(name: String): Int = when {
            name.startsWith("ds_specimen") -> SPECIMEN_ACCENTS
            name.startsWith(STOP) -> 1
            // A frame mid-way from one screen to the next, each with its own accent.
            name.startsWith("home_over_roll_leaving") -> 2
            // A back swipe held: Home over the editor still seen under it, the one time both show.
            name.startsWith("back_peek") -> 2
            // A grid and the editor crossfading under reduced motion, each with its own accent.
            name.startsWith("grid_reduced") || name.startsWith("photo_reduced") -> 2
            name.startsWith("prepare_3_preparing") -> 0
            else -> 1
        }

        /** The stop dialog over Preparing, whose Continuer is its one accent. */
        const val STOP = "prepare_3_preparing_stop"

        /** The export sheet offering only the photos changed, its key the one accent. */
        const val CHANGED = "export_changed"

        /** The export stopped, its resume the one accent. */
        const val STOPPED = "export_stopped"

        /** An export that failed on a photo, its resume the one accent. */
        const val FAILED = "export_3d_failed"

        /** A read-only roll's export that wrote nothing: no next step, so no accent. */
        const val READ_ONLY = "export_3e_failed_readonly"

        /** The accents a shot must show: the held finale its open key, the stop dialog its Continuer, an export its next step. */
        fun floor(name: String): Int = when {
            listOf(STOP, CHANGED, STOPPED, FAILED).any { name.startsWith(it) } -> 1
            else -> 0
        }

        /** What is wrong with `image` under `name`'s budget, or null. */
        fun overBudget(name: String, image: BufferedImage, density: Float): String? {
            val found = regions(image, density)
            if (found.size in floor(name)..budget(name)) return null
            val where = found.joinToString { "(${it.x}, ${it.y}, ${it.width} x ${it.height})" }
            return "$name shows ${found.size} accent regions, its budget ${floor(name)} to ${budget(name)}: $where"
        }

        /** Whether a pixel is the accent, whole or dimmed by a scrim: its three channels in the accent's own proportions. */
        fun accented(argb: Int): Boolean {
            val accent = DS.Colour.accent
            val dimmed = (argb shr 16 and 0xFF) / (accent.red * 255f)
            fun near(channel: Int, whole: Float) = abs(channel - whole * 255f * dimmed) <= REACH
            return dimmed in DIMMEST..1.01f && near(argb shr 8 and 0xFF, accent.green) && near(argb and 0xFF, accent.blue)
        }

        /** The regions of accent pixels, 8-connected, each at least `AREA` dp² at `density`, by their bounds. */
        fun regions(image: BufferedImage, density: Float): List<Rectangle> {
            val (w, h) = image.width to image.height
            val argb = image.getRGB(0, 0, w, h, null, 0, w)
            // A key's face is flat, where a paper of the same ivory has its grain: a pixel counts with its like beside or over it.
            val lit = BooleanArray(w * h) { (it % w > 0 && argb[it] == argb[it - 1] || it >= w && argb[it] == argb[it - w]) && accented(argb[it]) }
            val least = ceil(AREA * density * density).toInt()
            val stack = IntArray(w * h)
            val found = mutableListOf<Rectangle>()
            for (start in lit.indices) {
                if (!lit[start]) continue
                lit[start] = false
                var top = 0
                stack[top++] = start
                var area = 0
                var (left, right, high, low) = listOf(start % w, start % w, start / w, start / w)
                while (top > 0) {
                    val at = stack[--top]
                    val (x, y) = at % w to at / w
                    area++
                    left = minOf(left, x)
                    right = maxOf(right, x)
                    high = minOf(high, y)
                    low = maxOf(low, y)
                    for (dy in -1..1) for (dx in -1..1) {
                        val (nx, ny) = x + dx to y + dy
                        if (nx !in 0 until w || ny !in 0 until h) continue
                        val next = ny * w + nx
                        if (lit[next]) {
                            lit[next] = false
                            stack[top++] = next
                        }
                    }
                }
                if (area >= least) found += Rectangle(left, high, right - left + 1, low - high + 1)
            }
            // A region inside another's bounds is the same accent parted by a line drawn over it, a key's ring on its face.
            return found.filter { r -> found.none { it !== r && it.contains(r) } }
        }
    }
}
