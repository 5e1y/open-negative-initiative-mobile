package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

/** How long a notice of `text` stays, in milliseconds: longer for a long line, longest with an action to reach. */
fun noticeLife(text: String, action: Boolean): Long = when {
    action -> DS.NoticeStyle.actionLife
    text.length > DS.NoticeStyle.long -> DS.NoticeStyle.longLife
    else -> DS.NoticeStyle.life
}

/**
 * `ds::snackbar` (direction §4.14): an `ink` card, radius 16, at least 48 tall; `glyph` and `text` in Body `ground`, an
 * `action` at its end in Body Medium `ground`, never blue, or the whole card a key where `onTap` is given. It is
 * `onGone` once its `life` (lengthened as TalkBack asks) is spent or a swipe sends it away.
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
) {
    val gone by rememberUpdatedState(onGone)
    val access = LocalAccessibilityManager.current
    LaunchedEffect(text, action, life) {
        delay(access?.calculateRecommendedTimeoutMillis(life, containsIcons = true, containsText = true, containsControls = action != null) ?: life)
        gone()
    }
    val (swipe, away) = with(LocalDensity.current) { DS.NoticeStyle.swipe.toPx() to -(DS.NoticeStyle.height + DS.NoticeStyle.below).toPx() }
    val pulled = rememberPull()
    val scope = rememberCoroutineScope()
    val drag = rememberDraggableState { dy -> scope.launch { pulled.follow(min(0f, pulled.value + dy)) } }
    Row(
        modifier
            .graphicsLayer { translationY = pulled.value }
            .draggable(drag, Orientation.Vertical, onDragStopped = { speed ->
                // Past its threshold or flung up, it goes up and away; short of it, it settles back.
                if (pulled.value < -swipe || speed < 0f) {
                    pulled.release(away, speed)
                    gone()
                } else pulled.release(0f, speed)
            })
            .widthIn(min = DS.NoticeStyle.minWidth, max = DS.NoticeStyle.maxWidth)
            .heightIn(min = DS.NoticeStyle.height)
            .background(DS.NoticeStyle.fill, RoundedCornerShape(DS.NoticeStyle.radius))
            // Where it offers one thing the whole pill is its key, in no accent.
            .then(if (onTap == null) Modifier else Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onTap))
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = DS.NoticeStyle.padding, end = if (action == null) DS.NoticeStyle.padding else DS.Corner.none),
        horizontalArrangement = Arranged.inline,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(glyph, Modifier.size(DS.NoticeStyle.glyph), DS.Colour.ground)
        BasicText(
            text,
            Modifier.weight(1f, fill = false).padding(vertical = DS.NoticeStyle.paddingV),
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
 * Where the screen shown lets a notice lie: `room`, in the window, the capsule at its top (`middle`, centred in its
 * height) and centred across it (`start`, at its start).
 */
data class NoticeRoom(val room: Rect, val middle: Boolean, val start: Boolean)

/** The rooms the screens offer, the newest last: the root's one host lays the notice in it, so none goes unseen. */
@Stable
class NoticeRooms {
    internal val offered = mutableStateListOf<Pair<Any, NoticeRoom>>()

    val current: NoticeRoom? get() = offered.lastOrNull()?.second

    internal fun offer(by: Any, room: NoticeRoom) {
        val at = offered.indexOfFirst { it.first === by }
        if (at < 0) offered += by to room else if (offered[at].second != room) offered[at] = by to room
    }
}

val LocalNoticeRooms = staticCompositionLocalOf<NoticeRooms?> { null }

/**
 * This element's bounds offered as the notice's room while it is laid: under its top, or centred in it if `middle`;
 * across it, or at its start if `start`.
 */
@Composable
fun Modifier.noticeRoom(middle: Boolean = false, start: Boolean = false): Modifier {
    val rooms = LocalNoticeRooms.current ?: return this
    val by = remember { Any() }
    DisposableEffect(rooms) { onDispose { rooms.offered.removeAll { it.first === by } } }
    // Its place and size unclipped: a room of no height (a line between two others) still has its top and width.
    return onGloballyPositioned { rooms.offer(by, NoticeRoom(Rect(it.positionInRoot(), it.size.toSize()), middle, start)) }
}

/**
 * The root's notice host, as large as the window: `content` laid in the room the screen shown offers, or under the
 * window's safe top where none is offered; it takes no touch outside what it lays.
 */
@Composable
fun NoticeHost(rooms: NoticeRooms, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val safeTop = WindowInsets.safeDrawing.getTop(density)
    Layout(content, modifier) { measurables, constraints ->
        val shown = rooms.current
        val below = DS.NoticeStyle.below.roundToPx()
        val edge = DS.Touch.edge.roundToPx()
        val room = shown?.room ?: Rect(0f, safeTop.toFloat(), constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val wide = (room.width.roundToInt() - 2 * edge).coerceAtLeast(0)
        val placed = measurables.map { it.measure(Constraints(maxWidth = wide)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            for (p in placed) {
                val x = if (shown?.start == true) room.left.roundToInt() else (room.left + (room.width - p.width) / 2).roundToInt()
                val y = if (shown?.middle == true) (room.top + (room.height - p.height) / 2).roundToInt() else room.top.roundToInt() + below
                p.place(x, y)
            }
        }
    }
}
