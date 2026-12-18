package fr.courtillon.onimobile.ui

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.DevelopStyle
import fr.courtillon.onimobile.ds.LocalMotion
import fr.courtillon.onimobile.ds.breath
import fr.courtillon.onimobile.ds.surfacing
import fr.courtillon.onimobile.roll.Develop
import fr.courtillon.onimobile.roll.Laid
import fr.courtillon.onimobile.roll.Phase
import kotlin.math.min
import kotlin.math.roundToInt
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed

/** Whether a stand-in may be blurred: a render effect needs Android 12, and a shot is drawn without one. */
val LocalSoftFocus = staticCompositionLocalOf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }

/** Where an awaited photo lies in the box drawn on, past the stage once zoomed, and the stage it is cut to. */
internal class Lay(val photo: Rect, val stage: Rect)

private fun Bounds.rect() = Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())

/** The photo in `box` as the engine laid it at `at`; told no stage, its shape, else its tile's, fitted whole in the box. */
internal fun lay(at: Displayed?, tile: Size?, box: Rect): Lay? {
    val stage = at?.stage?.rect()?.takeIf { it.width > 0f && it.height > 0f }
    if (at != null && stage != null) return Lay(at.photo.rect(), stage.intersect(box))
    val shape = at?.let { Size(it.fullWidth.toFloat(), it.fullHeight.toFloat()) } ?: tile ?: return null
    if (shape.width <= 0f || shape.height <= 0f || box.width <= 0f || box.height <= 0f) return null
    val fit = min(box.width / shape.width, box.height / shape.height)
    val size = Size(shape.width * fit, shape.height * fit)
    return Lay(Rect(box.center - Offset(size.width / 2, size.height / 2), size), box)
}

/** What of the photo the stage shows, on whole pixels; none when it lies outside it. */
internal fun Lay.seen(): IntRect? {
    val cut = photo.intersect(stage)
    val on = IntRect(cut.left.roundToInt(), cut.top.roundToInt(), cut.right.roundToInt(), cut.bottom.roundToInt())
    return on.takeIf { it.width > 0 && it.height > 0 }
}

/** What stood over the stage and where, as last laid: kept while it surfaces, once the wait itself has ended. */
private class Standing(val phase: Phase, val tile: ImageBitmap?, val at: Displayed?)

/**
 * The next photo developing in: the canvas over the stage, on it the photo's tile blurred where the engine will lay it,
 * or its empty shape breathing, all leaving as one as the frame lands; `foot` covers the box's foot where no stage is told.
 */
@Composable
fun DevelopIn(develop: Develop, tiles: Map<Int, ImageBitmap>, laid: Laid?, modifier: Modifier = Modifier, foot: Float = 0f) {
    val covers = develop.phase.covers
    val share = surfacing(covers)
    val kept = remember { Ref<Standing>() }
    if (covers) kept.value = Standing(develop.phase, develop.photo?.let { tiles[it] }, laid?.takeIf { it.photo == develop.photo }?.at)
    val there by remember { derivedStateOf { share.value > 0f } }
    val standing = kept.value?.takeIf { there } ?: return
    val reduced = LocalMotion.current.reduced
    val blur = if (LocalSoftFocus.current && !reduced) with(LocalDensity.current) { DevelopStyle.blur.toPx() } else 0f
    val breathing = if (standing.phase == Phase.PLACEHOLDER && !reduced) breath() else null
    // The plate and what lies on it leave as one layer, so the frame never shows through one before the other.
    BoxWithConstraints(modifier.fillMaxSize().graphicsLayer { alpha = share.value }) {
        val box = Rect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight - foot)
        val lay = lay(standing.at, standing.tile?.let { Size(it.width.toFloat(), it.height.toFloat()) }, box)
        val stage = lay?.stage ?: box
        val seen = lay?.seen()
        Box(
            Modifier.matchParentSize().drawBehind {
                // The canvas over the whole stage: a wider photo left never shows round a narrower one.
                drawRect(DS.Colour.ground, stage.topLeft, stage.size)
                if (standing.phase == Phase.PLACEHOLDER && seen != null) {
                    val grey = lerp(DS.Colour.raised, DevelopStyle.breathTo, breathing?.value ?: 0f)
                    drawRect(grey, Offset(seen.left.toFloat(), seen.top.toFloat()), Size(seen.width.toFloat(), seen.height.toFloat()))
                }
            },
        )
        val tile = standing.tile
        if (standing.phase == Phase.STAND_IN && tile != null && lay != null && seen != null) StandIn(tile, lay.photo, seen, blur, share)
    }
}

/** The tile laid at the photo's rect, only `seen` of it drawn: one layer no larger than the stage, its blur clearing with `share`. */
@Composable
private fun StandIn(tile: ImageBitmap, photo: Rect, seen: IntRect, blur: Float, share: State<Float>) {
    Box(
        Modifier
            .layout { measurable, constraints ->
                val placed = measurable.measure(Constraints.fixed(seen.width, seen.height))
                layout(constraints.maxWidth, constraints.maxHeight) { placed.place(seen.left, seen.top) }
            }
            .graphicsLayer {
                // Clipped and clamped: the blur neither spills past the photo's edge nor darkens it.
                clip = true
                val radius = blur * share.value
                renderEffect = if (radius >= 1f) BlurEffect(radius, radius, TileMode.Clamp) else null
            }
            .drawBehind {
                drawImage(
                    tile,
                    dstOffset = IntOffset(photo.left.roundToInt() - seen.left, photo.top.roundToInt() - seen.top),
                    dstSize = IntSize(photo.right.roundToInt() - photo.left.roundToInt(), photo.bottom.roundToInt() - photo.top.roundToInt()),
                    filterQuality = FilterQuality.Low,
                )
            },
    )
}
