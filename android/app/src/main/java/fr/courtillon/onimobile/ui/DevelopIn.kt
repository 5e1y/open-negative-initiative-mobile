package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.roll.leavesMs
import fr.courtillon.onimobile.ds.bathLeaves
import fr.courtillon.onimobile.ds.BathPaths
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.Ref
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.surfacing
import fr.courtillon.onimobile.roll.Develop
import fr.courtillon.onimobile.roll.DevelopPhase
import fr.courtillon.onimobile.roll.Laid
import kotlin.math.min
import kotlin.math.roundToInt
import uniffi.oni_mobile_ffi.Displayed

/** Where an awaited photo lies in the box drawn on, past the stage once zoomed, and what it is cut to: the stage, the box zoomed. */
internal class DevelopSeat(val photo: Rect, val stage: Rect)

/**
 * The photo in `box` as the engine laid it at `at`; told no stage, its shape, else its preview's, fitted whole in
 * `room`, the stage the photo is fitted in.
 */
internal fun lay(at: Displayed?, shape: Size?, box: Rect, room: Rect = box): DevelopSeat? {
    val stage = at?.stage?.rect()?.takeIf { it.width > 0f && it.height > 0f }
    // Zoomed, the photo runs under the chrome as the engine draws it: cut to the whole box, not the stage.
    if (at != null && stage != null) return DevelopSeat(at.photo.rect(), if (at.fitted) stage.intersect(box) else box)
    val own = at?.let { Size(it.fullWidth.toFloat(), it.fullHeight.toFloat()) }?.takeIf { it.width > 0f && it.height > 0f }
    val fit = own ?: shape ?: return null
    if (fit.width <= 0f || fit.height <= 0f || room.width <= 0f || room.height <= 0f) return null
    val k = min(room.width / fit.width, room.height / fit.height)
    val size = Size(fit.width * k, fit.height * k)
    return DevelopSeat(Rect(room.center - Offset(size.width / 2, size.height / 2), size), room)
}

/** What of the photo is seen, on whole pixels; none when it lies outside what it is cut to. */
internal fun DevelopSeat.seen(): IntRect? {
    val cut = photo.intersect(stage)
    val on = IntRect(cut.left.roundToInt(), cut.top.roundToInt(), cut.right.roundToInt(), cut.bottom.roundToInt())
    return on.takeIf { it.width > 0 && it.height > 0 }
}

/** What stood over the stage and where, as last laid: kept while it surfaces, once the wait itself has ended. */
private class Standing(val phase: DevelopPhase, val preview: ImageBitmap?, val at: Displayed?)

/**
 * The next photo developing in: the canvas over the stage, on it the photo's own preview on the rect its frame lands
 * on, dissolving over that frame; with no preview, the frame comes up behind the bath's front. `stage` fits the photo while the engine tells no place, else the whole box.
 */
@Composable
fun DevelopIn(develop: Develop, preview: (Int) -> ImageBitmap?, laid: Laid?, modifier: Modifier = Modifier, stage: Rect? = null) {
    val covers = develop.phase.covers
    val share = surfacing(covers, leavesMs(develop.left))
    val kept = remember { Ref<Standing>() }
    // A hand-over composed afresh dissolves from what stood there.
    val stood = if (covers) develop.phase else develop.left.takeIf { develop.phase == DevelopPhase.SURFACING && kept.value == null }
    if (stood != null && stood.covers) kept.value = Standing(stood, develop.photo?.let(preview), laid?.takeIf { it.photo == develop.photo }?.at)
    val there by remember { derivedStateOf { share.value > 0f } }
    val standing = kept.value?.takeIf { there } ?: return
    val bath = remember { BathPaths() }
    val bathed = standing.phase == DevelopPhase.PLATE && standing.at != null
    // The plate and the preview leave as one layer, so the frame never shows through one before the other.
    BoxWithConstraints(modifier.fillMaxSize().graphicsLayer { alpha = if (bathed) 1f else share.value }) {
        val box = Rect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val picture = standing.preview?.takeIf { standing.phase == DevelopPhase.PREVIEW }
        val room = stage?.takeUnless { it.isEmpty } ?: box
        val lay = lay(standing.at, picture?.let { Size(it.width.toFloat(), it.height.toFloat()) }, box, room)
        Box(
            Modifier.matchParentSize().drawBehind {
                // The canvas taken off the photo as the bath crosses it, once its frame lies under.
                if (bathed && share.value < 1f) {
                    val on = lay?.seen() ?: return@drawBehind
                    val photo = Rect(on.left.toFloat(), on.top.toFloat(), on.right.toFloat(), on.bottom.toFloat())
                    return@drawBehind bathLeaves(bath, photo, 1f - share.value) { drawRect(DS.Colour.ground, photo.topLeft, photo.size) }
                }
                // The canvas over all the photo may cover: a wider or zoomed photo left never shows round a narrower one.
                drawRect(DS.Colour.ground, box.topLeft, box.size)
                val seen = lay?.seen() ?: return@drawBehind
                if (picture == null) return@drawBehind
                val at = lay.photo
                clipRect(seen.left.toFloat(), seen.top.toFloat(), seen.right.toFloat(), seen.bottom.toFloat()) {
                    drawImage(
                        picture,
                        dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()),
                        dstSize = IntSize(at.right.roundToInt() - at.left.roundToInt(), at.bottom.roundToInt() - at.top.roundToInt()),
                    )
                }
            },
        )
    }
}
