package fr.courtillon.onimobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.LookStyle
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.animatePress
import fr.courtillon.onimobile.ds.catchOn
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.noticeFloor
import fr.courtillon.onimobile.ds.popTo
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.roll.HeldLook
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The place of the tile at `at` on the grid, none past the last. */
internal fun LazyGridState.under(at: Offset): Int? = layoutInfo.let { l ->
    // An item is laid from where the content starts, a touch told from the grid's own top.
    val (x, y) = at.x.toInt() to at.y.toInt() + l.viewportStartOffset
    l.visibleItemsInfo.firstOrNull { x in it.offset.x until it.offset.x + it.size.width && y in it.offset.y until it.offset.y + it.size.height }?.index
}

/** The held look over the grid: where its disc stands under the finger, and whether each photo tapped takes it. */
@Stable
internal class LookBrush {
    /** The disc's way from its home, in pixels. */
    var way by mutableStateOf(Offset.Zero)
    var held by mutableStateOf(false)
    /** Let go here, the look goes: the disc was pulled down past its home with no photo passed. */
    var dropping by mutableStateOf(false)
    /** Touched and not dragged: every photo tapped takes the look, until it is touched again. */
    var armed by mutableStateOf(false)
    /** The disc's centre at home, in the grid's pixels, and its radius. */
    var home = Offset.Zero
    var reach = 0f
}

/**
 * The held look at the grid's foot, in a disc of the photo it was copied from. Dragged over the photos, each one it passes
 * takes the look, all in one step as the finger lifts; tapped, each photo tapped after it does; pulled down, it is let go.
 */
@Composable
internal fun BoxScope.LookBubble(m: RollModel, brush: LookBrush, state: LazyGridState, frames: List<Int>, head: Float) {
    val look = m.copied.takeIf { m.grid && !m.exportShown }
    val last = remember { arrayOfNulls<HeldLook>(1) }
    if (look != null) last[0] = look
    LaunchedEffect(look == null) { if (look == null) brush.armed = false }
    val share = animateChrome(if (look != null) 1f else 0f)
    val there by remember(share) { derivedStateOf { share.value > 0f } }
    if (look == null && !there) return
    val shown = last[0] ?: return
    BackHandler(brush.armed) { brush.armed = false }

    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    val reduced = reducedMotion()
    val photos by rememberUpdatedState(frames)
    val top by rememberUpdatedState(head)
    val press = animatePress(brush.held)
    val cross = fade(brush.dropping)
    val ring = fade(brush.armed)
    val hand = remember(m, brush, state, reduced) {
        object : BrushHand {
            private var homing: Job? = null
            override fun down() {
                homing?.cancel()
                brush.held = true
            }
            override fun tap() {
                brush.armed = !brush.armed
                haptics.tick()
            }
            override fun drag(from: Offset, to: Offset, below: Boolean) {
                brush.armed = false
                brush.way = to
                val pace = (state.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.width ?: return) / LookStyle.sampled
                // A quick finger goes over several tiles between two events: every one on its way is passed.
                val steps = ceil((to - from).getDistance() / pace).toInt().coerceAtLeast(1)
                for (k in 1..steps) {
                    val way = lerp(from, to, k / steps.toFloat())
                    // Neither the tile it lies on at home nor those under a pull down were aimed at.
                    if (way.getDistance() < brush.reach || way.y > abs(way.x)) continue
                    val at = brush.home + way
                    if (at.y <= top) continue
                    val i = state.under(at)?.let(photos::getOrNull) ?: continue
                    if (m.pass(i)) haptics.tick()
                }
                val drops = below && !m.passing
                if (drops != brush.dropping) {
                    brush.dropping = drops
                    if (drops) haptics.edge()
                }
            }
            override fun up(whole: Boolean) {
                brush.held = false
                val drops = brush.dropping
                if (whole && drops) m.dropLook() else if (whole) m.layPassed() else m.unpass()
                val from = brush.way
                if (from == Offset.Zero) return
                homing = scope.launch {
                    if (!reduced) catchOn(1f, 0f, 0f) { brush.way = from * it }
                    brush.way = Offset.Zero
                    brush.dropping = false
                }
            }
        }
    }
    val said = stringResource(R.string.look_brush)
    val drop = stringResource(R.string.look_drop)
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = LookStyle.bubbleFoot)
            .noticeFloor()
            .size(LookStyle.bubble)
            .onGloballyPositioned {
                brush.reach = it.size.width / 2f
                brush.home = it.positionInParent() + Offset(brush.reach, brush.reach)
            }
            .pointerInput(hand) { brushed(hand) }
            .semantics {
                contentDescription = said
                role = Role.Button
                selected = brush.armed
                onClick { hand.tap(); true }
                customActions = listOf(CustomAccessibilityAction(drop) { m.dropLook(); true })
            },
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationX = brush.way.x
                translationY = brush.way.y
                (share.value * (1f + LookStyle.bubbleGrows * press.value)).let { scaleX = it; scaleY = it }
                alpha = share.value.coerceIn(0f, 1f)
            }.drawWithContent {
                drawContent()
                if (ring.value > 0f) {
                    val w = LookStyle.ring.toPx()
                    drawCircle(DS.Colour.ink, size.minDimension / 2 + LookStyle.armedAir.toPx() + w / 2, alpha = ring.value, style = Stroke(w))
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.fillMaxSize().clip(CircleShape).background(DS.Colour.control).border(LookStyle.ring, DS.Colour.ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                shown.face?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - (1f - LookStyle.own) * cross.value }, contentScale = ContentScale.Crop) }
                    ?: Icon(Icons.paste, Modifier.size(DS.Touch.glyph).graphicsLayer { alpha = 1f - cross.value }, DS.Colour.ink)
                Icon(Icons.cross, Modifier.size(DS.Touch.glyph).graphicsLayer { alpha = cross.value }, DS.Colour.ink)
            }
        }
    }
}

/** What the hand on the disc does, the disc's way told from its home, lifted over the finger so the photo aimed at is seen. */
private interface BrushHand {
    fun down()
    fun tap()
    fun drag(from: Offset, to: Offset, below: Boolean)
    /** The finger lifted, or the gesture cut off (not `whole`). */
    fun up(whole: Boolean)
}

private suspend fun PointerInputScope.brushed(hand: BrushHand) = awaitEachGesture {
    val down = awaitFirstDown()
    down.consume()
    hand.down()
    val lift = Offset(0f, LookStyle.bubbleLift.toPx())
    val below = LookStyle.bubbleDrop.toPx()
    var travel = Offset.Zero
    var at = Offset.Zero
    var dragged = false
    var whole = false
    try {
        while (true) {
            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (!c.pressed) {
                whole = true
                c.consume()
                break
            }
            travel += c.positionChange()
            c.consume()
            if (!dragged && travel.getDistance() <= viewConfiguration.touchSlop) continue
            dragged = true
            // Pulled down it stays under the finger, so letting it go reads as putting it away.
            val falls = travel.y > 0f
            val to = if (falls) travel else travel - lift * (-travel.y / lift.y).coerceIn(0f, 1f)
            hand.drag(at, to, below = travel.y > below)
            at = to
        }
    } finally {
        if (whole && !dragged) hand.tap()
        hand.up(whole)
    }
}

/** Photo `i`'s tile as the held look passes over it: it gives, and keeps a line round it until the look lies on it. */
internal fun Modifier.passed(m: RollModel, i: Int): Modifier = composed {
    val held = i in m.passed
    val give = remember { motionShare(0f) }
    val reduced = reducedMotion()
    LaunchedEffect(held) {
        if (!held || reduced) return@LaunchedEffect
        give.snapTo(1f)
        give.popTo(0f)
    }
    val line = fade(held)
    graphicsLayer { (1f - LookStyle.tileGives * give.value).let { scaleX = it; scaleY = it } }.drawWithContent {
        drawContent()
        if (line.value <= 0f) return@drawWithContent
        val w = LookStyle.ring.toPx()
        drawRect(DS.Colour.ink, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), alpha = line.value, style = Stroke(w))
    }
}
