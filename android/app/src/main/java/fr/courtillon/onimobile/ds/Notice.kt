package fr.courtillon.onimobile.ds

// stand-in for w1-09: its capsule as judged, with w2-46's `onTap` and `life`.

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min

/** Whether the phone asks for no motion, its animations turned off: things then only fade. */
@Composable
fun stillMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}

/** How long a notice of `text` stays, in milliseconds: longer for a long line, longest with an action to reach. */
fun noticeLife(text: String, action: Boolean): Long = when {
    action -> DS.NoticeStyle.actionLife
    text.length > DS.NoticeStyle.long -> DS.NoticeStyle.longLife
    else -> DS.NoticeStyle.life
}

/**
 * A passing fact on the chrome's edge: a pill of `glyph` and one line of `text`, an `action` in the accent at its end, or
 * the whole pill a key where `onTap` is given; it is `onGone` once its `life` is spent or a swipe up sends it away.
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
    LaunchedEffect(text, action, life) {
        delay(life)
        gone()
    }
    val swipe = with(LocalDensity.current) { DS.NoticeStyle.swipe.toPx() }
    val pulled = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val drag = rememberDraggableState { dy -> scope.launch { pulled.snapTo(min(0f, pulled.value + dy)) } }
    val style = textStyle(TextRole.LABEL).copy(fontSize = DS.NoticeStyle.text, fontWeight = FontWeight.Medium)
    Row(
        modifier
            .graphicsLayer { translationY = pulled.value }
            .draggable(drag, Orientation.Vertical, onDragStopped = { speed ->
                // Past its threshold or flung up, it goes; short of it, it settles back.
                if (pulled.value < -swipe || speed < 0f) gone() else pulled.animateTo(0f, spring(DS.NoticeStyle.damping, DS.NoticeStyle.stiffness))
            })
            .widthIn(min = DS.NoticeStyle.minWidth, max = DS.NoticeStyle.maxWidth)
            .heightIn(min = DS.NoticeStyle.height)
            .veil(DS.NoticeStyle.height / 2, float = true)
            // Where it offers one thing the whole pill is its key, in no accent.
            .then(if (onTap == null) Modifier else Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onTap))
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = DS.NoticeStyle.padH, end = if (action == null) DS.NoticeStyle.padH else DS.Radius.none),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(glyph, Modifier.size(DS.NoticeStyle.glyph), DS.NoticeStyle.glyphInk)
        Spacer(Modifier.width(DS.NoticeStyle.gap))
        BasicText(text, Modifier.weight(1f, fill = false), style = style.copy(color = DS.NoticeStyle.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
        // The action takes the pill's whole height under the finger, its end padding inside its own reach.
        if (action != null) Box(
            Modifier
                .heightIn(min = DS.NoticeStyle.height)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onAction)
                .padding(start = DS.NoticeStyle.padH, end = DS.NoticeStyle.padH),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(action, style = style.copy(color = DS.Signal.accent), maxLines = 1)
        }
    }
}
