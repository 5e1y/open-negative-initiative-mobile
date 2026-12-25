package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsStyle
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.toSize
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Tag
import fr.courtillon.onimobile.ds.fade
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
        m.displayed?.let { tagAt(it, corner, tag, inset) - origin() }
            ?: tagIn(m.picture?.let { wholeIn(stage, it.width, it.height) } ?: Rect(Offset.Zero, stage), corner, tag, inset)
    }
    val crowded by remember(m, crowd) { derivedStateOf { m.displayed?.let { crowded(it, crowd) } == true } }
    // The figure as said, a whole percent, so a pinch recomposes the tag only when the figure changes; -1 is Fit.
    val said by remember(m) { derivedStateOf { m.zoom?.let { if (it.fitted) -1 else (it.scale * 100).roundToInt() } } }
    Box(modifier.fillMaxSize().onSizeChanged { stage = it.toSize() }) {
        Pinned(stringResource(R.string.tag_before), m.comparing && m.splitAt == null || m.dusting.before, Corner.TOP_LEFT, seat, plate = true)
        // No figure for a photo whose picture is not in yet.
        val figure = said
        if (figure != null && m.pictured()) {
            val text = if (figure < 0) stringResource(R.string.tag_fit) else stringResource(R.string.percent, figure)
            Pinned(text, m.zoomSaid && !(crowded && m.comparing), Corner.TOP_RIGHT, seat)
        }
    }
}

/** One tag in its corner: it comes by a fade and goes by a shorter one. */
@Composable
private fun Pinned(text: String, shown: Boolean, corner: Corner, seat: (Corner, Size) -> Offset, plate: Boolean = false) {
    val opacity = fade(shown)
    val there by remember { derivedStateOf { opacity.value > 0f } }
    if (!shown && !there) return
    val place = Modifier.graphicsLayer {
        // On whole pixels, so the words stay sharp wherever the photo's edge falls.
        val at = seat(corner, size)
        translationX = at.x.roundToInt().toFloat()
        translationY = at.y.roundToInt().toFloat()
        alpha = opacity.value
    }
    // Before is said as the side plate says a name: the same dark round plate, Label Medium in ink.
    if (plate) BeforePlate(text, place) else Tag(text, place)
}

/** The Before plate over the photo's corner: the side plate's fill, height and ends, its word in Label Medium. */
@Composable
internal fun BeforePlate(text: String, modifier: Modifier) {
    Box(
        modifier
            .drawBehind { drawRoundRect(ToolsStyle.plateFill, cornerRadius = CornerRadius(size.height / 2)) }
            .heightIn(min = ToolsStyle.plateHeight)
            .padding(horizontal = ToolsStyle.platePad, vertical = ToolsStyle.plateLift),
        contentAlignment = Alignment.Center,
    ) { Label(text, role = TextRole.LABEL, tone = Tone.INK, emphasis = true) }
}
