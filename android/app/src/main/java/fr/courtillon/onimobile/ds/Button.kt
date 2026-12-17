package fr.courtillon.onimobile.ds

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** PLAIN is a flat key; ACCENT, KEYCAP and AWAITED raised keycaps for a commit; DESTRUCTIVE a flat key in red ink. */
enum class ButtonKind { PLAIN, ACCENT, DESTRUCTIVE, KEYCAP, AWAITED }
enum class ButtonSize { REGULAR, SMALL }

/** A flat key's face: lit while `on`, the hand's veil laid over it while pressed. */
fun buttonFill(kind: ButtonKind, on: Boolean, pressed: Boolean): Color = when {
    on -> DS.Colour.on
    capped(kind) -> capFace(kind)
    pressed -> DS.Colour.pressed.compositeOver(DS.Colour.face)
    else -> DS.Colour.face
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
    ButtonKind.ACCENT -> DS.Colour.accent
    ButtonKind.AWAITED -> DS.Colour.awaited
    else -> DS.Colour.raised
}

private fun Color.compositeOver(under: Color): Color {
    val a = alpha + under.alpha * (1f - alpha)
    if (a == 0f) return Color.Transparent
    val mix = { o: Float, u: Float -> (o * alpha + u * under.alpha * (1f - alpha)) / a }
    return Color(mix(red, under.red), mix(green, under.green), mix(blue, under.blue), a)
}

/**
 * The studio's keys: a commit is a keycap raised in its socket, its legend in capitals, sinking under the finger and
 * held down while `on`; any other a flat key on the face grey, lit while `on`. A `lamp` says whether what it names holds.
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
    clicked: () -> Unit,
) {
    val small = size == ButtonSize.SMALL
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    // A tap however short keeps the cap down `holdMs`, so the press is seen.
    var down by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (pressed) down = true else if (down) {
            delay(DS.ButtonStyle.holdMs)
            down = false
        }
    }
    val height = if (small) DS.ButtonStyle.smallHeight else DS.ButtonStyle.height
    val pad = if (small) DS.ButtonStyle.smallPadding else DS.ButtonStyle.padding
    val tone = buttonInk(kind, on && !capped(kind))
    val shape = RoundedCornerShape(DS.ButtonStyle.radius)
    val base = modifier
        .height(height)
        .defaultMinSize(minWidth = height)
        .clickable(touch, null, enabled = enabled, role = Role.Button, onClick = clicked)
        .semantics { contentDescription = help }
    val words: @Composable () -> Unit = {
        Row(
            Modifier.padding(horizontal = if (text.isEmpty()) 0.dp else pad),
            horizontalArrangement = Arrangement.spacedBy(DS.Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A glyph that points on, as Next's chevron, follows its words.
            if (icon != null && !iconAfter) Icon(icon, Modifier.size(DS.ButtonStyle.icon), ink(tone))
            if (text.isNotEmpty()) {
                if (capped(kind)) Label(text.uppercase(), role = TextRole.CAPTION, tone = tone, weight = FontWeight.Bold)
                else Label(text, role = TextRole.BUTTON, tone = tone)
            }
            if (icon != null && iconAfter) Icon(icon, Modifier.size(DS.ButtonStyle.icon), ink(tone))
        }
    }
    if (capped(kind)) {
        val depth by animateFloatAsState(if (enabled && (down || pressed || on)) 1f else 0f, tween(DS.Motion.riseMs.toInt()), label = "press")
        val face = if (enabled) capFace(kind) else DS.Colour.raised
        Box(base.drawBehind { cap(face, depth, height.toPx()) }, contentAlignment = Alignment.Center) {
            Box(Modifier.padding(top = DS.ButtonStyle.travel * depth).alpha(if (enabled) 1f else DS.State.disabled)) { words() }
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
private fun androidx.compose.ui.graphics.drawscope.DrawScope.cap(face: Color, depth: Float, tall: Float) {
    val radius = DS.ButtonStyle.radius.toPx()
    drawRoundRect(DS.Colour.socket, cornerRadius = CornerRadius(radius))
    val ring = DS.ButtonStyle.ring.toPx() + DS.ButtonStyle.pressInset.toPx() * depth
    val travel = DS.ButtonStyle.travel.toPx() * depth
    val at = Offset(ring, ring + travel)
    val box = Size(size.width - 2 * ring, size.height - 2 * ring)
    val points = tall / density / DS.PHONE
    keycap(face, at, box, radius - ring, DS.ButtonStyle.wall.toPx(), DS.ButtonStyle.foot.toPx() - travel, false, points)
}

/** A latch's lamp: dark on its glass, lit in the phosphor's light while what it latches holds. */
@Composable
fun Lamp(lit: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(DS.ButtonStyle.lamp)
            .background(if (lit) DS.Colour.latch else DS.Colour.screen, CircleShape)
            .border(DS.Stroke.line, if (lit) DS.Colour.latch else DS.Colour.inkSecondary, CircleShape),
    )
}

/** A bar's key: its glyph alone on no face, the hand's veil under the finger; `help` is its name. */
@Composable
fun IconButton(
    icon: ImageVector,
    help: String,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.REGULAR,
    enabled: Boolean = true,
    clicked: () -> Unit,
) {
    val side = if (size == ButtonSize.SMALL) DS.ButtonStyle.smallHeight else DS.ButtonStyle.height
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val veil by animateColorAsState(if (enabled && pressed) DS.Colour.pressed else Color.Transparent, tween(DS.Motion.quickMs.toInt()), label = "veil")
    Box(
        modifier
            .size(side)
            .width(side)
            .clip(RoundedCornerShape(DS.Radius.badge))
            .background(veil)
            .clickable(touch, null, enabled = enabled, role = Role.Button) { clicked() }
            .semantics { contentDescription = help }
            .alpha(if (enabled) 1f else DS.State.disabled),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, Modifier.size(DS.ButtonStyle.icon), DS.Colour.selected)
    }
}
