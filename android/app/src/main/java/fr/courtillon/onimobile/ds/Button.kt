package fr.courtillon.onimobile.ds

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** PLAIN is a flat key; ACCENT, KEYCAP and AWAITED raised keycaps for a commit; DESTRUCTIVE a flat key in red ink. */
enum class ButtonKind { PLAIN, ACCENT, DESTRUCTIVE, KEYCAP, AWAITED }
/** REGULAR and SMALL take a finger's height; COMPACT is a sheet's head's; DOCK the one key docked at a screen's foot. */
enum class ButtonSize { REGULAR, SMALL, COMPACT, DOCK }

/** A flat key's face: lit while `on`, the hand's veil laid over it while pressed. */
fun buttonFill(kind: ButtonKind, on: Boolean, pressed: Boolean): Color = when {
    on -> DS.ButtonStyle.on
    capped(kind) -> capFace(kind)
    pressed -> DS.Colour.pressed.compositeOver(DS.Colour.lifted)
    else -> DS.Colour.lifted
}

/** The words' ink on a key of `kind`. */
fun buttonInk(kind: ButtonKind, on: Boolean): Tone = when {
    on -> Tone.PRIMARY
    kind == ButtonKind.ACCENT -> Tone.ON_FILL
    kind == ButtonKind.AWAITED -> Tone.ON_WARNING
    kind == ButtonKind.DESTRUCTIVE -> Tone.DESTRUCTIVE
    kind == ButtonKind.KEYCAP -> Tone.SELECTED
    else -> Tone.PRIMARY
}

private fun capped(kind: ButtonKind) = kind == ButtonKind.ACCENT || kind == ButtonKind.KEYCAP || kind == ButtonKind.AWAITED

private fun capFace(kind: ButtonKind): Color = when (kind) {
    ButtonKind.ACCENT -> DS.Signal.accent
    ButtonKind.AWAITED -> DS.Signal.awaited
    else -> DS.Colour.lifted
}

private fun Color.compositeOver(under: Color): Color {
    val a = alpha + under.alpha * (1f - alpha)
    if (a == 0f) return Color.Transparent
    val mix = { o: Float, u: Float -> (o * alpha + u * under.alpha * (1f - alpha)) / a }
    return Color(mix(red, under.red), mix(green, under.green), mix(blue, under.blue), a)
}

/**
 * The studio's keys: a commit is a keycap in its socket, sinking under the finger (`interaction`'s press), held down while
 * `on`, given way to a hollow holding its words while `sunk`; any other a flat key, lit while `on`. A `lamp` says it holds.
 * A key `working` keeps its face, never greyed: a spinner in its glyph's place, `working`'s words in its own, no press.
 */
@Composable
fun Button(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    help: String = text,
    kind: ButtonKind = ButtonKind.PLAIN,
    size: ButtonSize = ButtonSize.REGULAR,
    on: Boolean = false,
    enabled: Boolean = true,
    lamp: Boolean? = null,
    iconAfter: Boolean = false,
    sunk: Boolean = false,
    working: String? = null,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    clicked: () -> Unit,
) {
    val small = size != ButtonSize.REGULAR
    val docked = size == ButtonSize.DOCK
    val pressed by interaction.collectIsPressedAsState()
    // A tap however short keeps the cap down `holdMs`, so the press is seen; a keycap is felt as it goes down.
    val haptics = LocalHaptics.current
    var down by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (pressed && enabled && (kind == ButtonKind.KEYCAP || kind == ButtonKind.AWAITED)) haptics.tick()
        if (pressed) down = true else if (down) {
            delay(DS.ButtonStyle.holdMs)
            down = false
        }
    }
    val height = when (size) {
        ButtonSize.REGULAR -> DS.ButtonStyle.height
        ButtonSize.SMALL -> DS.ButtonStyle.smallHeight
        ButtonSize.COMPACT -> DS.ButtonStyle.compact
        ButtonSize.DOCK -> DS.DockStyle.key
    }
    val pad = when (size) {
        ButtonSize.REGULAR -> DS.ButtonStyle.padding
        ButtonSize.DOCK -> DS.DockStyle.keyPad
        else -> DS.ButtonStyle.smallPadding
    }
    val glyph = if (docked) DS.DockStyle.icon else DS.ButtonStyle.icon
    // A sunk key's words keep the bar's ink, never the white over a fill.
    val tone = if (sunk) Tone.SELECTED else buttonInk(kind, on && !capped(kind))
    val shape = RoundedCornerShape(height / 2)
    // The docked key grows with its words, at a larger font, and its width follows a new label on a spring.
    val base = modifier
        .then(if (docked) Modifier.animateContentSize(DS.Spring.pop(IntSize.VisibilityThreshold)).heightIn(min = height) else Modifier.height(height))
        .defaultMinSize(minWidth = if (docked) DS.DockStyle.keyMin else height)
        // A commit is felt as it is let go, once it has been done; a flat key says nothing.
        .clickable(interaction, null, enabled = enabled, role = Role.Button) {
            if (working != null) return@clickable
            if (kind == ButtonKind.ACCENT) haptics.commit()
            clicked()
        }
        .semantics { contentDescription = working ?: help }
    // The glyph hands over to the wait's ring, both laid while they cross.
    val work by animateFloatAsState(if (working != null) 1f else 0f, tween(DS.Motion.handoverMs, easing = LinearOutSlowInEasing), label = "work")
    val mark: @Composable () -> Unit = {
        Box(Modifier.size(glyph), contentAlignment = Alignment.Center) {
            if (icon != null && work < 1f) Icon(icon, Modifier.matchParentSize().alpha(1f - work), ink(tone))
            if (work > 0f) Spinner(Modifier.matchParentSize().alpha(work), ink(tone))
        }
    }
    val said = working ?: text
    val words: @Composable () -> Unit = {
        Row(
            Modifier.padding(horizontal = if (text.isEmpty()) 0.dp else pad, vertical = if (docked) DS.DockStyle.keyPadV else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(if (docked) DS.DockStyle.iconGap else DS.ButtonStyle.iconGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A glyph that points on, as Next's chevron, follows its words.
            if ((icon != null || work > 0f) && !iconAfter) mark()
            val weight = if (capped(kind)) FontWeight.SemiBold else null
            if (said.isNotEmpty() && docked) {
                val by = with(LocalDensity.current) { DS.DockStyle.slide.roundToPx() }
                // The old words rise and fade as the new ones come up from under them.
                AnimatedContent(
                    said,
                    transitionSpec = {
                        val rise = tween<IntOffset>(DS.DockStyle.slideMs)
                        (slideInVertically(rise) { by } + fadeIn(tween(DS.DockStyle.slideMs))) togetherWith
                            (slideOutVertically(rise) { -by } + fadeOut(tween(DS.DockStyle.slideMs)))
                    },
                    label = "words",
                ) { Label(it, role = TextRole.BUTTON, tone = tone, weight = weight) }
            } else if (said.isNotEmpty()) {
                Label(said, role = TextRole.BUTTON, tone = tone, weight = weight)
            }
            if ((icon != null || work > 0f) && iconAfter) mark()
        }
    }
    if (capped(kind)) {
        val depth by animateFloatAsState(if (enabled && (down || pressed || on)) 1f else 0f, tween(DS.Motion.riseMs.toInt()), label = "press")
        // A key handing its blue to another on the screen, or taking it back, changes face over the handover.
        val face by animateColorAsState(if (enabled) capFace(kind) else DS.Colour.lifted, tween(DS.Motion.handoverMs), label = "face")
        // The cap and the hollow are two layers whose opacities cross, so neither is drawn again on the way.
        val sink by animateFloatAsState(if (sunk) 1f else 0f, tween(if (sunk) DS.Motion.fadeInMs else DS.Motion.fadeOutMs), label = "sink")
        Box(base, contentAlignment = Alignment.Center) {
            if (sink < 1f) Box(Modifier.matchParentSize().graphicsLayer { alpha = 1f - sink }.drawBehind { cap(face, depth) })
            if (sink > 0f) {
                // Concentric with the cap: inset alike on every side, its corners the cap's less the inset.
                val inset = (height - DS.ButtonStyle.sunk) / 2
                // The layer spans the key, so the ridge under the hollow's foot is not cut while it fades.
                Box(Modifier.matchParentSize().graphicsLayer { alpha = sink }.padding(inset).hollow(DS.ButtonStyle.radius - inset, floor = DS.Colour.hollow))
            }
            Box(Modifier.padding(top = DS.ButtonStyle.travel * depth * (1f - sink) * 2).alpha(if (enabled) 1f else DS.State.disabled)) { words() }
            if (lamp != null) Lamp(lamp, Modifier.align(Alignment.CenterEnd).padding(end = pad / 2))
        }
        return
    }
    val fill by animateColorAsState(buttonFill(kind, on, enabled && (pressed || down)), tween(DS.Motion.quickMs.toInt()), label = "fill")
    Box(base.alpha(if (enabled) 1f else DS.State.disabled).clip(shape).background(fill), contentAlignment = Alignment.Center) {
        words()
        if (lamp != null) Lamp(lamp, Modifier.align(Alignment.CenterEnd).padding(end = pad / 2))
    }
}

/** A keycap of `face` in its socket, the ring widening and the cap sinking as `depth` goes from rest to pressed. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.cap(face: Color, depth: Float) {
    val radius = DS.ButtonStyle.radius.toPx()
    drawRoundRect(DS.Colour.hollow, cornerRadius = CornerRadius(radius))
    val ring = DS.ButtonStyle.ring.toPx()
    val sunk = ring + DS.ButtonStyle.pressInset.toPx() * depth
    val at = Offset(sunk, sunk + DS.ButtonStyle.travel.toPx() * depth)
    val rest = Size(size.width - 2 * ring, size.height - 2 * ring)
    cap(face, at, Size(size.width - 2 * sunk, size.height - 2 * sunk), radius - ring, depth, rest)
}

/** A latch's lamp: dark on its glass, lit in the phosphor's light while what it latches holds. */
@Composable
fun Lamp(lit: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(DS.ButtonStyle.lamp)
            .background(if (lit) DS.Colour.latch else DS.Colour.screen, CircleShape)
            .border(DS.Stroke.hairline, if (lit) DS.Colour.latch else DS.Ink.secondary, CircleShape),
    )
}

/** A bar's key: its glyph alone on no face, the hand's veil under the finger (`interaction`'s press); `help` is its name. */
@Composable
fun IconButton(
    icon: ImageVector,
    help: String,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.REGULAR,
    enabled: Boolean = true,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    clicked: () -> Unit,
) {
    val side = when (size) {
        ButtonSize.REGULAR -> DS.ButtonStyle.height
        ButtonSize.SMALL -> DS.ButtonStyle.smallHeight
        ButtonSize.COMPACT -> DS.ButtonStyle.compact
        ButtonSize.DOCK -> DS.DockStyle.key
    }
    val pressed by interaction.collectIsPressedAsState()
    val veil by animateColorAsState(if (enabled && pressed) DS.Colour.pressed else Color.Transparent, tween(DS.Motion.quickMs.toInt()), label = "veil")
    // Felt as it goes down; disabled, a tap is still taken, to be refused.
    val haptics = LocalHaptics.current
    LaunchedEffect(pressed) { if (pressed && enabled) haptics.tick() }
    Box(
        modifier
            .size(side)
            .width(side)
            .clip(RoundedCornerShape(DS.Corner.well))
            .background(veil)
            .clickable(interaction, null, role = Role.Button) { if (enabled) clicked() else haptics.refuse() }
            .semantics {
                contentDescription = help
                if (!enabled) disabled()
            }
            .alpha(if (enabled) 1f else DS.State.disabled),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, Modifier.size(DS.ButtonStyle.icon), DS.Ink.selected)
    }
}
