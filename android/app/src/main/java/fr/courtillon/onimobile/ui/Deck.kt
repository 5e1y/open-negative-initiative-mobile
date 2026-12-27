package fr.courtillon.onimobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.BarKeyStyle
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Field
import fr.courtillon.onimobile.ds.FieldHand
import fr.courtillon.onimobile.ds.FieldInks
import fr.courtillon.onimobile.ds.FieldPlace
import fr.courtillon.onimobile.ds.FieldSide
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.itemPress
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.shrinks
import fr.courtillon.onimobile.ds.squircle
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Slide
import fr.courtillon.onimobile.roll.field
import fr.courtillon.onimobile.roll.valueOf
import kotlin.math.roundToInt
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Key

/**
 * How far the one tier has gone from the row to what is open in its place, each from 0 to 1: `away`, the row gone; `raise`,
 * the open face out of its swatch; `wide`, the square's, which alone makes the tier taller. With motion reduced (`still`)
 * they fade and nothing travels.
 */
@Stable
internal class Tier(private val gone: () -> Float, private val risen: () -> Float, private val widened: () -> Float, val still: Boolean) {
    /** The effects the face last held, a control's and the square's, kept while they leave. */
    var control: String? = null
    var square: String? = null

    /** The face's ground now, measured from the tier's foot; none before one was laid. */
    var ground: (() -> Rect)? = null

    val away get() = gone().coerceIn(0f, 1f)
    val raise get() = risen().coerceIn(0f, 1f)
    val wide get() = widened().coerceIn(0f, 1f)

    /** The face's share between a control's shape and the square's: its own from the first, one passing into the other. */
    val shape get() = if (square == null) 0f else if (control == null) 1f else wide
}

/** The tier for the effect `open`, `rowed` where a row of looks to try stands for it, no face with it. */
@Composable
internal fun rememberTier(open: Effect?, rowed: Boolean): Tier {
    val still = reducedMotion()
    val face = open != null && !rowed
    val square = open?.field != null
    val gone = animateChrome(if (open != null) 1f else 0f)
    val risen = animateChrome(if (face) 1f else 0f)
    val widened = animateChrome(if (square) 1f else 0f)
    val lights = fade(open != null) to fade(face)
    val tier = remember(still) {
        Tier({ if (still) lights.first.value else gone.value }, { if (still) lights.second.value else risen.value }, { widened.value }, still)
    }
    if (face) if (square) tier.square = open?.key else tier.control = open?.key
    // What has left is let go, so the next one grows from its own swatch.
    val down by remember(tier) { derivedStateOf { tier.raise == 0f } }
    val narrow by remember(tier) { derivedStateOf { tier.wide == 0f } }
    val whole by remember(tier) { derivedStateOf { tier.wide == 1f } }
    if (down && !face) { tier.control = null; tier.square = null }
    if (narrow && !square) tier.square = null
    if (whole && square) tier.control = null
    return tier
}

/** A face's outline at `r`: the swatches' own corners. */
private fun Density.faceOf(r: Rect): Path = squircle(r, minOf(ToolsStyle.swatchCorner.toPx(), r.minDimension / 2))

/** The row coming back at the fingers' reach, over the face still leaving, yet seen from under it. */
internal fun Modifier.underFace(tier: Tier): Modifier = drawWithContent {
    val r = tier.ground?.takeIf { tier.raise > 0f && !tier.still }?.invoke()?.translate(0f, size.height)
    if (r == null) drawContent() else clipPath(faceOf(r), ClipOp.Difference) { this@drawWithContent.drawContent() }
}

/** Laid at `rect`, in its parent's pixels, whatever its own size asks; read as it is laid, so it moves without recomposing. */
private fun Modifier.at(rect: Density.() -> Rect): Modifier = layout { measurable, c ->
    val r = rect()
    val p = measurable.measure(Constraints.fixed(r.width.roundToInt().coerceAtLeast(0), r.height.roundToInt().coerceAtLeast(0)))
    layout(c.maxWidth, c.maxHeight) { p.place(r.left.roundToInt(), r.top.roundToInt()) }
}

/** Where all lies on a deck `wide` across and `tall` high, its foot the row's; every rect in its pixels. */
private class Plan(density: Density, wide: Dp, tall: Dp, val square: Dp, size: ToolsSize) : Density by density {
    private val s = ToolsStyle
    private val side = (s.swatchEnds + s.swatchInset).toPx()
    private val gap = s.deckGap.toPx()
    private val right = wide.toPx() - side
    private val foot = tall.toPx() - s.swatchInset.toPx()
    private val swatch = size.carousel.toPx()
    private val face = size.face.toPx()
    private val c = square.toPx()
    val done = Rect(right - s.done.toPx(), foot - face, right, foot)
    /** Done widened by `more`, as the key that takes the dust away is. */
    fun done(more: Dp) = done.copy(left = done.left - more.toPx())
    /** A control's face, `keys` standing between it and Done. */
    fun control(keys: Float) = Rect(side, foot - face, done.left - gap - keys * (done.width + gap), foot)

    /** Key `i` of `keys` beside it, each Done's own size, the last one next to it. */
    fun beside(i: Int, keys: Int): Rect = done.translate((i - keys) * (done.width + gap), 0f)

    val field = Rect(side, foot - c, side + c, foot)

    /** The keys beside the square, two across and three down; Done is the last, in the corner it holds whatever is open. */
    fun cell(i: Int): Rect {
        val from = field.right + gap
        val across = (right - from - gap) / 2
        val down = (c - 2 * gap) / 3
        val left = from + (i % 2) * (across + gap)
        val top = foot - c + (i / 2) * (down + gap)
        return Rect(left, top, left + across, top + down)
    }

    /** Swatch `key`'s ground where the row has it now, none out of sight. */
    fun swatch(list: LazyListState, key: String?): Rect? {
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
        val inset = s.swatchInset.toPx()
        val end = (item.offset + item.size - info.viewportStartOffset).toFloat()
        return Rect(end - swatch + inset, foot - face, end - inset, foot)
    }
}

private fun over(t: Float, from: Float): Float = ((t - from) / ToolsStyle.showsOver).coerceIn(0f, 1f)

/**
 * What is open in the row's place (owner's call): its swatch grown into the control's face, its own keys then Done at its right,
 * all of one shape; Colour's into the square, its keys beside it and Done the last of them. `list` is the row under it, `tall` the deck at its highest.
 */
@Composable
internal fun Deck(m: RollModel, logic: ToolsLogic, state: ToolsState, tier: Tier, size: ToolsSize, wide: Dp, square: Dp, asks: ToolsAsks, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val tall = deckHeight(size, square)
    val plan = remember(density, wide, tall, square, size) { Plan(density, wide, tall, square, size) }
    val there by remember(tier) { derivedStateOf { tier.away > 0f } }
    if (logic.open == null && !there) return
    val all = logic.all
    val control = all.firstOrNull { it.key == tier.control }
    val field = all.firstOrNull { it.key == tier.square }
    val last = field ?: control
    // What stands beside the face, held as it was while it leaves; the face gives it its room, or takes it back, from one control to the next.
    val held = remember { mutableStateOf(emptyList<Beside>()) }
    val live = control != null && logic.open?.key == control.key
    if (live) held.value = beside(m, control, all)
    val sides = held.value
    val kept = remember { mutableStateOf(sides) }
    if (sides.isNotEmpty()) kept.value = sides
    val room = animateChrome(sides.size.toFloat())
    // The face's ground now, between its swatch, its control's shape and the square's.
    val target = { lerp(plan.control(room.value), plan.field, tier.shape) }
    val ground = {
        val to = target()
        val from = plan.swatch(state.carousel, last?.key) ?: to.scaled(ToolsStyle.faceFrom)
        if (tier.still) to else lerp(from, to, tier.raise)
    }
    tier.ground = { ground().translate(0f, -with(density) { tall.toPx() }) }
    Box(modifier.size(wide, tall)) {
        // Between its keys what is open lets no touch through to the row under it; over a control's face the tools on the
        // photo keep theirs. Put away it holds none, lying under the row coming back.
        logic.open?.let { Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(if (it.field != null) tall else size.carousel).pointerInput(Unit) {}) }
        // The keys come from under the face, which passes over their places on its way.
        field?.field?.let { FieldKeys(m, it, tier, plan) }
        val besides = kept.value
        besides.forEachIndexed { i, b ->
            // The nearest to Done comes first, as the square's keys do.
            val lag = ToolsStyle.showsFrom - ToolsStyle.keyLag * (besides.size - i)
            BesideKey(m, b, all, asks.zone, Modifier.at { plan.beside(i, besides.size) }.graphicsLayer {
                arrives(minOf(over(tier.raise, lag), (room.value - i).coerceIn(0f, 1f), if (tier.square == null) 1f else 1f - over(tier.wide, 0f)), tier.still)
            }, enabled = live && b in sides)
        }
        val more = dustRoom(m, logic)
        val end = Modifier.at { lerp(plan.done(more), plan.cell(DONE), tier.shape) }.graphicsLayer { arrives(over(tier.away, ToolsStyle.showsFrom), tier.still) }
        if (logic.open == Effect.Dust) DustKeyFace(m, logic, end) else DoneKey(m, logic, end)
        if (last != null) Box(Modifier.fillMaxSize().drawWithContent {
            // Settled, a control's ground is drawn whole and the square is its own.
            val done = tier.raise == 1f && (tier.shape == 0f || tier.shape == 1f)
            if (done && tier.shape == 1f) return@drawWithContent drawContent()
            val r = ground()
            val alpha = if (tier.still || plan.swatch(state.carousel, last.key) == null) tier.raise else 1f
            val face = faceOf(r)
            drawPath(face, ToolsStyle.swatchGround, alpha)
            if (done) drawContent() else clipPath(face) { this@drawWithContent.drawContent() }
        }) {
            if (control != null) Box(
                Modifier.at { plan.control(room.value) }.graphicsLayer {
                    alpha = shows(tier) * (1f - over(tier.wide, 0f)).let { if (tier.square == null) 1f else it }
                    translationX = ground().center.x - plan.control(room.value).center.x
                },
            ) {
                // Its last control stands while the square takes its place, or while it leaves.
                val open = logic.open?.takeIf { it.field == null } ?: control
                Zone(m, all, open, state, size, asks.zone)
            }
            if (field != null) Box(
                Modifier.at { plan.field }.graphicsLayer {
                    val r = ground()
                    val k = r.height / plan.field.height
                    transformOrigin = TransformOrigin.Center
                    scaleX = k
                    scaleY = k
                    translationX = r.center.x - plan.field.center.x
                    translationY = r.center.y - plan.field.center.y
                    alpha = shows(tier) * if (tier.control == null) 1f else over(tier.wide, 0f)
                },
            ) { field.field?.let { FieldPad(m, it, state) } }
            // The swatch's own glyph and name leave from the face they became.
            Box(
                Modifier.at { Rect(Offset.Zero, Size(size.carousel.toPx(), size.carousel.toPx())) }.graphicsLayer {
                    val r = ground()
                    translationX = r.center.x - this.size.width / 2
                    translationY = r.center.y - this.size.height / 2
                    alpha = if (plan.swatch(state.carousel, last.key) == null) 0f else (1f - tier.raise * ToolsStyle.partFade).coerceIn(0f, 1f)
                }.clearAndSetSemantics {},
            ) { EffectFace(m, last, nameOf(last), size, size.carousel, size.carousel, NONE, itemPress(false)) }
        }
    }
}

/** The square on the phone's side, centred in the column's height over its keys, Done the last; it fades in where it stands. */
@Composable
internal fun SideField(m: RollModel, logic: ToolsLogic, c: Control.Field, state: ToolsState, tier: Tier, square: Dp, modifier: Modifier = Modifier) {
    val hold = if (logic.up) Modifier.pointerInput(Unit) {} else Modifier
    Column(modifier.then(hold).width(square).graphicsLayer { arrives(shows(tier), tier.still) }, verticalArrangement = ToolsStyle.deckRows) {
        FieldPad(m, c, state, Modifier.size(square))
        // Read across as upright, Done at the foot's right.
        for (row in 0..DONE / 2) Row(Modifier.fillMaxWidth().height(DS.Touch.target), horizontalArrangement = ToolsStyle.toolKeys) {
            for (cell in row * 2..row * 2 + 1) {
                val place = Modifier.weight(1f).fillMaxHeight()
                val key = c.keys.getOrNull(cell)
                if (cell == DONE) DoneKey(m, logic, place) else if (key != null) FieldKey(m, key, place) else Spacer(place)
            }
        }
    }
}

/** The deck at its highest: the square, inset as the row's swatches are. */
internal fun deckHeight(size: ToolsSize, square: Dp): Dp = maxOf(size.carousel, square + ToolsStyle.swatchInset * 2)

/** How much of what stands on the face is seen. */
private fun shows(tier: Tier): Float = if (tier.still) tier.raise else over(tier.raise, ToolsStyle.showsFrom)

/** A key come to `share` of itself: in opacity, and from a little under its size unless `still`. */
private fun GraphicsLayerScope.arrives(share: Float, still: Boolean) {
    alpha = share
    val k = if (still) 1f else ToolsStyle.keyFrom + (1f - ToolsStyle.keyFrom) * share
    scaleX = k
    scaleY = k
}

private fun Rect.scaled(k: Float): Rect = Rect(center.x - width * k / 2, center.y - height * k / 2, center.x + width * k / 2, center.y + height * k / 2)

private val NONE = mutableFloatStateOf(0f)

/** Done's cell beside the square, and how many keys come before it. */
private const val DONE = 5

/** A key of the tier: its squircle ground, the hand's veil over it, `ringed` where it is the one chosen. */
@Composable
internal fun TierKey(ground: Color, enabled: Boolean, clicked: () -> Unit, modifier: Modifier = Modifier, ringed: () -> Float = { 0f }, content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    Box(
        modifier
            .drawBehind { tierKey(ground, press.veil, ringed()) }
            .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = clicked),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.graphicsLayer { scaleX = press.held; scaleY = press.held }) { content() } }
}

private fun DrawScope.tierKey(ground: Color, veil: Float, ring: Float) {
    val r = minOf(ToolsStyle.doneCorner.toPx(), size.minDimension / 2)
    val face = squircle(Rect(Offset.Zero, size), r)
    drawPath(face, ground)
    if (veil > 0f) drawPath(face, BarKeyStyle.pressVeil, alpha = veil)
    if (ring > 0f) {
        val line = ToolsStyle.swatchRing.toPx()
        drawPath(squircle(Rect(Offset.Zero, size).deflate(line / 2), r - line / 2), ToolsStyle.swatchEdge, alpha = ring, style = Stroke(line))
    }
}

/**
 * What is open put away, the row back: at the foot's right whatever it is; a screen reader passes to the next effect from it.
 * The black's point is laid where it stands, which puts its tool away; its own key or the phone's back leaves the black as it was. The crop is laid by it alone, as one step.
 */
@Composable
private fun DoneKey(m: RollModel, logic: ToolsLogic, modifier: Modifier) {
    val lays = logic.open == Effect.Base && m.basePoint != null
    val crops = logic.open == Effect.Crop
    val said = stringResource(if (lays) R.string.base_confirm_here else if (crops) R.string.crop_done else R.string.effect_done)
    val next = stringResource(R.string.effect_next)
    val previous = stringResource(R.string.effect_previous)
    TierKey(DS.Colour.control, logic.open != null, { if (lays) m.dropPoint() else if (crops) m.cropping.done() else logic.back() }, modifier.semantics {
        contentDescription = said
        if (logic.at != null) customActions = listOf(
            CustomAccessibilityAction(next) { logic.stepped(1); true },
            CustomAccessibilityAction(previous) { logic.stepped(-1); true },
        )
    }) { Icon(Icons.check, Modifier.size(ToolsStyle.doneGlyph), DS.Colour.ink) }
}

/** The balance's keys beside the square, each coming a little after the one below it; the one held ringed. */
@Composable
private fun FieldKeys(m: RollModel, c: Control.Field, tier: Tier, plan: Plan) {
    c.keys.forEachIndexed { i, k ->
        FieldKey(m, k, Modifier.at { plan.cell(i) }.graphicsLayer {
            arrives(over(minOf(tier.raise, tier.wide), ToolsStyle.showsFrom - ToolsStyle.keyLag * i), tier.still)
        })
    }
}

@Composable
private fun FieldKey(m: RollModel, k: Key, modifier: Modifier) {
    val haptics = LocalHaptics.current
    val lit = fade(k.pressed)
    TierKey(DS.Colour.surface, true, {
        haptics.tick()
        m.turnTo(k.id)
    }, modifier.semantics { selected = k.pressed }, ringed = { lit.value }) {
        Label(k.label, Modifier.padding(horizontal = ToolsStyle.keySide).shrinks(), role = TextRole.CAPTION, tone = if (k.pressed) Tone.INK else Tone.INK2, centred = true)
    }
}

/** The square itself, on the open photo: its places read behind the hand once it opens and for each photo after. */
@Composable
internal fun FieldPad(m: RollModel, c: Control.Field, state: ToolsState, modifier: Modifier = Modifier) {
    LaunchedEffect(m.photo?.index) { m.readPlaces() }
    val reset = stringResource(R.string.effect_reset)
    val more = stringResource(R.string.effect_more)
    val less = stringResource(R.string.effect_less)
    // A screen reader's way round the drag: each side a tick either way, each key, the rest.
    val nudge = { across: Int, up: Int ->
        m.grab()
        m.slideField((c.across.at + across * NUDGE).coerceIn(0f, 1f), (c.up.at + up * NUDGE).coerceIn(0f, 1f))
        m.release()
        true
    }
    Field(
        c.label,
        valueOf(c, stringResource(R.string.keys_by_hand)).orEmpty(),
        FieldSide(c.across.label, c.across.readout.text(), c.across.at, c.across.ticks.map { it.at to it.whole }),
        FieldSide(c.up.label, c.up.readout.text(), c.up.at, c.up.ticks.map { it.at to it.whole }),
        remember(m.places) { m.places.map { FieldPlace(it.key, it.across, it.up, it.from) } },
        FieldInks(ink(c.across.low), ink(c.across.high), ink(c.up.low), ink(c.up.high)),
        object : FieldHand {
            override fun grab(carried: Boolean) {
                state.sliding = true
                m.pick(c.id)
                m.grab(if (carried) Slide.Two(c.across.at, c.up.at) else null)
            }
            override fun slide(across: Float, up: Float) = m.slideField(across, up)
            override fun release(on: String?) {
                state.sliding = false
                m.release(on)
            }
            override fun reset() {
                m.rest(c.id)
            }
        },
        modifier.fillMaxSize().semantics {
            customActions = listOf(
                CustomAccessibilityAction("${c.across.label}, $more") { nudge(1, 0) },
                CustomAccessibilityAction("${c.across.label}, $less") { nudge(-1, 0) },
                CustomAccessibilityAction("${c.up.label}, $more") { nudge(0, 1) },
                CustomAccessibilityAction("${c.up.label}, $less") { nudge(0, -1) },
            ) + listOfNotNull(if (!c.atRest) CustomAccessibilityAction(reset) { m.rest(c.id); true } else null)
        },
    )
}

/** A screen reader's step on the square, a share of its side. */
private const val NUDGE = 0.025f
