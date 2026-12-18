package fr.courtillon.onimobile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.toSize
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Tag
import fr.courtillon.onimobile.ds.TagSeat
import fr.courtillon.onimobile.roll.RollModel
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The photo's corner a tag is pinned in. */
internal enum class Corner { TOP_LEFT, TOP_RIGHT }

/** What the stage shows of the photo: the photo whole while it is fitted, the stage once it is zoomed past it. */
internal fun seen(d: Displayed): Rect {
    val (photo, stage) = d.photo.rect() to d.stage.rect()
    return Rect(max(photo.left, stage.left), max(photo.top, stage.top), min(photo.right, stage.right), min(photo.bottom, stage.bottom))
}

/** Where a tag of size `tag` lies, `inset` inside `corner` of what is `seen` of the photo. */
internal fun tagIn(seen: Rect, corner: Corner, tag: Size, inset: Float): Offset = when (corner) {
    Corner.TOP_LEFT -> Offset(seen.left + inset, seen.top + inset)
    Corner.TOP_RIGHT -> Offset(seen.right - inset - tag.width, seen.top + inset)
}

/** Where a tag lies on the photo as the engine laid it: in its corner, sliding along the stage's edge once zoomed. */
internal fun tagAt(d: Displayed, corner: Corner, tag: Size, inset: Float): Offset = tagIn(seen(d), corner, tag, inset)

/** Whether what is seen of the photo is too narrow for two tags, so the one in use shows alone. */
internal fun crowded(d: Displayed, crowd: Float): Boolean = seen(d).width < crowd

/**
 * The words pinned on the print, laid over the whole stage: Before in its top left corner as long as it is compared,
 * the zoom in its top right while the model says it. They follow the photo's rect without being composed again; the
 * engine's rect is on the surface, whose point `origin` is this box's corner.
 */
@Composable
internal fun Tags(m: RollModel, modifier: Modifier = Modifier, origin: () -> Offset = { Offset.Zero }) {
    val (inset, crowd) = with(LocalDensity.current) { TagSeat.inset.toPx() to TagSeat.crowd.toPx() }
    // The stage stands for the photo until the engine has told where it lies.
    var stage by remember { mutableStateOf(Size.Zero) }
    val seat = { corner: Corner, tag: Size ->
        m.displayed?.let { tagAt(it, corner, tag, inset) - origin() } ?: tagIn(Rect(Offset.Zero, stage), corner, tag, inset)
    }
    val crowded by remember(m, crowd) { derivedStateOf { m.displayed?.let { crowded(it, crowd) } == true } }
    val zoom = m.zoom
    Box(modifier.fillMaxSize().onSizeChanged { stage = it.toSize() }) {
        Pinned(stringResource(R.string.tag_before), m.comparing && m.splitAt == null, Corner.TOP_LEFT, seat)
        if (zoom != null) {
            val figure = if (zoom.fitted) stringResource(R.string.tag_fit) else stringResource(R.string.percent, (zoom.scale * 100).roundToInt())
            Pinned(figure, m.zoomSaid && !(crowded && m.comparing), Corner.TOP_RIGHT, seat)
        }
    }
}

/** One tag in its corner: it comes by a fade as it grows out of that corner, and goes by a shorter fade. */
@Composable
private fun Pinned(text: String, shown: Boolean, corner: Corner, seat: (Corner, Size) -> Offset) {
    val fade = animateFloatAsState(if (shown) 1f else 0f, tween(if (shown) DS.Motion.fadeInMs else DS.Motion.fadeOutMs), label = "tag")
    val grown = remember { Animatable(1f) }
    LaunchedEffect(shown) {
        // A tag already there when the screen is laid stands whole: only one that comes grows.
        if (!shown || fade.value == 1f) return@LaunchedEffect
        grown.snapTo(TagSeat.enterFrom)
        grown.animateTo(1f, spring(TagSeat.popDamping, TagSeat.popStiffness))
    }
    val there by remember { derivedStateOf { fade.value > 0f } }
    if (!shown && !there) return
    Tag(
        text,
        Modifier.graphicsLayer {
            // On whole pixels, so the words stay sharp wherever the photo's edge falls.
            val at = seat(corner, size)
            translationX = at.x.roundToInt().toFloat()
            translationY = at.y.roundToInt().toFloat()
            alpha = fade.value
            scaleX = grown.value
            scaleY = grown.value
            transformOrigin = TransformOrigin(if (corner == Corner.TOP_LEFT) 0f else 1f, 0f)
        },
    )
}
