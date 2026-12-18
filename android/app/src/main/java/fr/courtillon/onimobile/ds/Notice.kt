package fr.courtillon.onimobile.ds

import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.em
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.roundToInt

/** How long a notice of `text` stays, in milliseconds: longer for a long line, longest with an action to reach. */
fun noticeLife(text: String, action: Boolean): Long = when {
    action -> DS.NoticeStyle.actionLife
    text.length > DS.NoticeStyle.long -> DS.NoticeStyle.longLife
    else -> DS.NoticeStyle.life
}

/** The strip's to-measure sign, which the type does not draw: an inline ring and dot at the text's cap height. */
private const val TARGET = "\u25ce"

private fun signed(text: String): AnnotatedString = buildAnnotatedString {
    text.split(TARGET).forEachIndexed { k, part ->
        if (k > 0) appendInlineContent(TARGET, TARGET)
        append(part)
    }
}

private val signs = mapOf(
    TARGET to InlineTextContent(Placeholder(DS.NoticeStyle.signEm.em, DS.NoticeStyle.signEm.em, PlaceholderVerticalAlign.AboveBaseline)) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val r = size.minDimension / 2
                val c = Offset(size.width / 2, size.height / 2)
                drawCircle(DS.Colour.ground, r * DS.NoticeStyle.signRing, c, style = Stroke(r * DS.NoticeStyle.signStroke))
                drawCircle(DS.Colour.ground, r * DS.NoticeStyle.signDot, c)
            },
        )
    },
)

/**
 * `ds::snackbar` (direction §4.14): an `ink` card, radius 16, at least 48 tall; `glyph` and `text` in Body `ground`, an
 * `action` at its end in Body Medium `ground`, never blue, or the whole card a key where `onTap` is given. It is
 * `onGone` once its `life` (lengthened as TalkBack asks) is spent or a swipe sends it away. Told politely; a `failed` one at once.
 */
@Composable
fun NoticeCapsule(
    text: String,
    glyph: ImageVector,
    action: String?,
    onAction: () -> Unit,
    onGone: () -> Unit,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null,
    life: Long = noticeLife(text, action != null || onTap != null),
    failed: Boolean = false,
) {
    val gone by rememberUpdatedState(onGone)
    val access = LocalAccessibilityManager.current
    val drags = remember { MutableInteractionSource() }
    val held by drags.collectIsDraggedAsState()
    // Its life runs again from the start once a finger lets it go.
    LaunchedEffect(text, action, life, held) {
        if (held) return@LaunchedEffect
        delay(access?.calculateRecommendedTimeoutMillis(life, containsIcons = true, containsText = true, containsControls = action != null) ?: life)
        gone()
    }
    val (swipe, fling, off) = with(LocalDensity.current) {
        Triple(DS.NoticeStyle.swipe.toPx(), DS.SheetStyle.flingClose.toPx(), DS.NoticeStyle.maxWidth.toPx())
    }
    val pulled = rememberPull()
    // The finger moves it at once; only the let-go animates.
    val drag = rememberDraggableState { dx -> pulled.follow(pulled.value + dx) }
    Row(
        modifier
            .graphicsLayer {
                translationX = pulled.value
                alpha = 1f - (abs(pulled.value) / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
            }
            .draggable(drag, Orientation.Horizontal, interactionSource = drags, onDragStopped = { speed ->
                // Past its threshold or flung, it goes off the way it was sent; short of it, it settles back.
                val away = pulled.value.sign.takeIf { abs(pulled.value) > swipe } ?: speed.sign.takeIf { abs(speed) > fling }
                if (away != null && away != 0f) {
                    pulled.release(away * off, speed)
                    gone()
                } else pulled.release(0f, speed)
            })
            // Full width inside the gutter, over a ground fade so it never sits raw on live rows.
            .fillMaxWidth()
            .drawBehind { groundFade(DS.NoticeStyle.fade.toPx()) }
            .heightIn(min = DS.NoticeStyle.height)
            .background(DS.NoticeStyle.fill, RoundedCornerShape(DS.NoticeStyle.radius))
            // Where it offers one thing the whole pill is its key, in no accent.
            .then(if (onTap == null) Modifier else Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onTap))
            .semantics { liveRegion = if (failed) LiveRegionMode.Assertive else LiveRegionMode.Polite }
            .padding(start = DS.NoticeStyle.padding, end = if (action == null) DS.NoticeStyle.padding else DS.Corner.none),
        horizontalArrangement = Arranged.inline,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(glyph, Modifier.size(DS.NoticeStyle.glyph), DS.Colour.ground)
        BasicText(
            signed(text),
            Modifier.weight(1f, fill = false).padding(vertical = DS.NoticeStyle.paddingV),
            inlineContent = signs,
            style = textStyle(TextRole.BODY, Tone.ON_INK),
            maxLines = DS.NoticeStyle.lines,
            overflow = TextOverflow.Ellipsis,
        )
        // The action takes the pill's whole height under the finger, its end padding inside its own reach.
        if (action != null) Box(
            Modifier
                .heightIn(min = DS.NoticeStyle.height)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onAction)
                .padding(horizontal = DS.NoticeStyle.padding),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(action, style = textStyle(TextRole.BODY, Tone.ON_INK, emphasis = true), maxLines = 1)
        }
    }
}

/**
 * The tops of what floats at the foot of the screen shown (its keys, its pill), in the window: the notice lies 8 above
 * the highest, or 8 above the bottom inset where none is offered.
 */
@Stable
class NoticeFloors {
    internal val offered = mutableStateMapOf<Any, Float>()
    internal val lanes = mutableStateMapOf<Any, Pair<Float, Float>>()

    val top: Float? get() = offered.values.minOrNull()

    /** The span across the window a notice is centred in, its left and width; the window's whole width if none. */
    val lane: Pair<Float, Float>? get() = lanes.values.firstOrNull()

    internal val cardLanes = mutableStateMapOf<Any, Pair<Float, Float>>()

    /** The span cards and sheets keep to, as Prepare's column on its side; the window's whole width if none. */
    val card: Pair<Float, Float>? get() = cardLanes.values.firstOrNull()
}

val LocalNoticeFloors = staticCompositionLocalOf<NoticeFloors?> { null }

/** This element offered as the floor a notice stands `air` above while it is laid, as long as it reaches the screen's foot. */
@Composable
fun Modifier.noticeFloor(air: Dp = DS.NoticeStyle.below): Modifier {
    val more = with(LocalDensity.current) { (air - DS.NoticeStyle.below).toPx() }
    val floors = LocalNoticeFloors.current ?: return this
    val by = remember { Any() }
    DisposableEffect(floors) { onDispose { floors.offered.remove(by) } }
    return onGloballyPositioned {
        val (top, root) = it.positionInRoot().y to it.findRootCoordinates().size.height
        // A key laid higher, as Home's beside its rolls on a phone on its side, is no floor.
        if (root - (top + it.size.height) <= root * DS.NoticeStyle.footShare) floors.offered[by] = top - more else floors.offered.remove(by)
    }
}

/** This element's span across the window offered as the lane a notice is centred in, as the editor's column on its side. */
@Composable
fun Modifier.noticeLane(): Modifier {
    val floors = LocalNoticeFloors.current ?: return this
    val by = remember { Any() }
    DisposableEffect(floors) { onDispose { floors.lanes.remove(by) } }
    return onGloballyPositioned { floors.lanes[by] = it.positionInRoot().x to it.size.width.toFloat() }
}

/** This element's span offered as the lane of notices, cards and sheets alike, as Prepare's column on its side. */
@Composable
fun Modifier.cardLane(): Modifier {
    val floors = LocalNoticeFloors.current ?: return this
    val by = remember { Any() }
    DisposableEffect(floors) { onDispose { floors.cardLanes.remove(by) } }
    return noticeLane().onGloballyPositioned { floors.cardLanes[by] = it.positionInRoot().x to it.size.width.toFloat() }
}

/** A full-width layer's content laid in the offered card lane, its own width the lane's; as is with none. */
@Composable
fun Modifier.inCardLane(): Modifier {
    val lane = LocalNoticeFloors.current?.card ?: return this
    return layout { measurable, c ->
        val w = lane.second.roundToInt().coerceIn(0, c.maxWidth)
        val p = measurable.measure(c.copy(minWidth = 0, maxWidth = w))
        layout(c.maxWidth, p.height) { p.place(lane.first.roundToInt() + (w - p.width) / 2, 0) }
    }
}

/** The ground spread `f` past every edge of what is drawn, fading to nothing at its outer rim. */
private fun DrawScope.groundFade(f: Float) {
    val ground = DS.Colour.ground
    val clear = ground.copy(alpha = 0f)
    val tall = size.height + 2 * f
    val edge = f / tall
    drawRect(
        Brush.verticalGradient(0f to clear, edge to ground, 1f - edge to ground, 1f to clear, startY = -f, endY = size.height + f),
        topLeft = Offset(-f, -f),
        size = Size(size.width + 2 * f, tall),
    )
}

/**
 * The root's notice host, as large as the window (direction §2.5, §4.14): `content` centred across it, 8 above what
 * floats at the screen's foot, or 8 above the bottom inset; it takes no touch outside what it lays.
 */
@Composable
fun NoticeHost(floors: NoticeFloors, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val safeBottom = WindowInsets.safeDrawing.getBottom(density)
    Layout(content, modifier) { measurables, constraints ->
        val float = DS.NoticeStyle.below.roundToPx()
        val edge = DS.Touch.edge.roundToPx()
        val floor = floors.top?.roundToInt() ?: (constraints.maxHeight - safeBottom)
        val (left, span) = floors.lane?.let { it.first.roundToInt() to it.second.roundToInt() } ?: (0 to constraints.maxWidth)
        val wide = (span - 2 * edge).coerceAtLeast(0)
        val placed = measurables.map { it.measure(Constraints(maxWidth = wide)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            // Two at once stack up from the floor, 8 apart.
            var foot = floor - float
            for (p in placed) {
                p.place(left + (span - p.width) / 2, foot - p.height)
                if (p.height > 0) foot -= p.height + float
            }
        }
    }
}
