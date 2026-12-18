package fr.courtillon.onimobile.ds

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Whether the blue is held by a card or a question over the screen: provided at the root, and false again inside them. */
val LocalAccentHeld = staticCompositionLocalOf { false }

/**
 * PLAIN is a flat key; ACCENT, KEYCAP and AWAITED raised keycaps for a commit; DESTRUCTIVE a flat key in red ink;
 * QUIET grey words on the bare ground that sink into the tabs' hollow under the finger.
 */
enum class ButtonKind { PLAIN, ACCENT, DESTRUCTIVE, KEYCAP, AWAITED, QUIET }
/**
 * REGULAR and SMALL take a finger's height; COMPACT is a sheet's head's, its close key and its actions; BAR is the
 * editor bar's Export, a round face in the box its bar gives it, a pill as tall when it shows its words; DOCK the one
 * key docked at a screen's foot; CHIP a key small enough to ride a line of words.
 */
enum class ButtonSize { REGULAR, SMALL, COMPACT, BAR, DOCK, CHIP }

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
 * `on`, given way to a hollow holding its words while `sunk`; any other a flat key, lit while `on`. A `lamp` says it holds,
 * and `state`, if given, is what TalkBack says it holds; `face` draws the words in their ink where they move (a number
 * rolling), `text` still naming the key; `glyph` draws the key's mark in `icon`'s place. A key `working` keeps its
 * face, never greyed: a spinner in its glyph's place, `working`'s words in its own, no press.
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
    state: String? = null,
    working: String? = null,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    glyph: (@Composable (Color) -> Unit)? = null,
    face: (@Composable (Tone) -> Unit)? = null,
    clicked: () -> Unit,
) {
    // While a card or a question holds the screen's one blue, this screen's own accent stands as a neutral cap.
    val drawn = if (kind == ButtonKind.ACCENT && LocalAccentHeld.current) ButtonKind.KEYCAP else kind
    val small = size != ButtonSize.REGULAR
    val bar = size == ButtonSize.BAR
    val docked = size == ButtonSize.DOCK
    val pressed by interaction.collectIsPressedAsState()
    // A tap however short keeps the cap down `holdMs`, so the press is seen; a keycap is felt as it goes down.
    val haptics = LocalHaptics.current
    var down by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (pressed && enabled && (drawn == ButtonKind.KEYCAP || drawn == ButtonKind.AWAITED || drawn == ButtonKind.QUIET)) haptics.tick()
        if (pressed) down = true else if (down) {
            delay(DS.ButtonStyle.holdMs)
            down = false
        }
    }
    val height = when (size) {
        ButtonSize.REGULAR -> DS.ButtonStyle.height
        ButtonSize.SMALL -> DS.ButtonStyle.smallHeight
        ButtonSize.COMPACT -> DS.ButtonStyle.compact
        ButtonSize.BAR -> DS.BarStyle.key
        ButtonSize.DOCK -> DS.DockStyle.key
        ButtonSize.CHIP -> ChipStyle.keyHeight
    }
    val pad = when {
        bar -> DS.BarStyle.wordPad
        docked -> DS.DockStyle.keyPad
        size == ButtonSize.CHIP -> ChipStyle.keyPadding
        small -> DS.ButtonStyle.smallPadding
        else -> DS.ButtonStyle.padding
    }
    val glyphSide = when {
        bar && text.isNotEmpty() -> DS.BarStyle.wordGlyph
        docked -> DS.DockStyle.icon
        else -> DS.ButtonStyle.icon
    }
    // A sunk key's words keep the bar's ink, never the white over a fill.
    val tone = if (sunk) Tone.SELECTED else buttonInk(drawn, on && !capped(drawn))
    val shape = RoundedCornerShape(height / 2)
    // A bar's key takes the box its bar gives it, its face laid inside; the docked key grows with its words.
    val sized = when {
        bar -> modifier.defaultMinSize(height, height)
        docked -> modifier.settleSize().heightIn(min = height).defaultMinSize(minWidth = DS.DockStyle.keyMin)
        else -> modifier.height(height).defaultMinSize(minWidth = height)
    }
    val base = sized
        // A commit is felt as it is let go, once it has been done; a flat key says nothing.
        .clickable(interaction, null, enabled = enabled, role = Role.Button) {
            if (working != null) return@clickable
            if (drawn == ButtonKind.ACCENT) haptics.commit()
            clicked()
        }
        .semantics {
            contentDescription = working ?: help
            if (state != null) stateDescription = state
        }
    // The glyph hands over to the wait's ring, both laid while they cross.
    val work by animateHandover(if (working != null) 1f else 0f)
    val mark: @Composable () -> Unit = {
        Box(Modifier.size(glyphSide), contentAlignment = Alignment.Center) {
            if (icon != null && work < 1f) Icon(icon, Modifier.matchParentSize().alpha(1f - work), ink(tone))
            if (work > 0f) Spinner(Modifier.matchParentSize().alpha(work), ink(tone))
        }
    }
    val said = working ?: text
    val words: @Composable () -> Unit = {
        Row(
            Modifier.padding(horizontal = if (text.isEmpty()) 0.dp else pad, vertical = if (docked) DS.DockStyle.keyPadV else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(if (bar) DS.BarStyle.wordGap else if (docked) DS.DockStyle.iconGap else DS.ButtonStyle.iconGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A glyph that points on, as Next's chevron, follows its words; one that changes as its key's work goes is its owner's.
            if (glyph != null) glyph(ink(tone))
            else if ((icon != null || work > 0f) && !iconAfter) mark()
            if (face != null) face(tone)
            // The docked key's old words rise and fade as the new ones come up from under them.
            else if (said.isNotEmpty() && docked) Handover(said, rise = { _, _ -> DS.FilmStyle.countRise }) { Label(it, role = TextRole.KEY, tone = tone) }
            else if (said.isNotEmpty()) Label(said, role = TextRole.KEY, tone = tone)
            if ((icon != null || work > 0f) && iconAfter) mark()
        }
    }
    if (kind == ButtonKind.QUIET) {
        // The hollow comes as fast as a press and leaves as slow as a release; at rest nothing is drawn round the words.
        val sink by fade(enabled && (down || pressed))
        val inset = (height - DS.ButtonStyle.sunk) / 2
        Box(base.alpha(if (enabled) 1f else DS.State.disabled), contentAlignment = Alignment.Center) {
            if (sink > 0f) Box(Modifier.matchParentSize().graphicsLayer { alpha = sink }.padding(vertical = inset).hollow(DS.ButtonStyle.sunk / 2))
            Quiet(text, icon)
        }
        return
    }
    if (capped(drawn)) {
        val depth by pressDepth(enabled && (down || pressed || on))
        val face = if (enabled) capFace(drawn) else DS.Colour.lifted
        // The cap and the hollow are two layers whose opacities cross, so neither is drawn again on the way.
        val sink by fade(sunk)
        // A bar's face is round, `export` tall in whatever box its bar gives it; its hollow a circle as concentric.
        val hollowRadius = if (bar) DS.ButtonStyle.sunk / 2 else DS.ButtonStyle.radius - (height - DS.ButtonStyle.sunk) / 2
        Box(base, contentAlignment = Alignment.Center) {
            if (sink < 1f) Box(
                Modifier.matchParentSize().graphicsLayer { alpha = 1f - sink }.drawBehind {
                    val ring = DS.ButtonStyle.ring.toPx()
                    if (bar) cap(face, depth, (this.size.height - DS.BarStyle.export.toPx()) / 2 - ring, DS.BarStyle.export.toPx() / 2 + ring)
                    else cap(face, depth, 0f, DS.ButtonStyle.radius.toPx())
                },
            )
            if (sink > 0f) {
                // Concentric with the cap, inset alike on every side; the layer spans the key, so the ridge under the
                // hollow's foot is not cut while it fades.
                Box(Modifier.matchParentSize().graphicsLayer { alpha = sink }.inset(DS.ButtonStyle.sunk).hollow(hollowRadius, floor = DS.Colour.hollow))
            }
            Box(Modifier.padding(top = DS.ButtonStyle.travel * depth * (1f - sink) * 2).alpha(if (enabled) 1f else DS.State.disabled)) { words() }
            if (lamp != null) Lamp(lamp, Modifier.align(Alignment.CenterEnd).padding(end = pad / 2))
        }
        return
    }
    val fill = buttonFill(drawn, on, enabled && (pressed || down))
    Box(base.alpha(if (enabled) 1f else DS.State.disabled).clip(shape).background(fill), contentAlignment = Alignment.Center) {
        words()
        if (lamp != null) Lamp(lamp, Modifier.align(Alignment.CenterEnd).padding(end = pad / 2))
    }
}

/** A quiet key's face: its glyph, then its word, in the secondary ink; the hollow keeps `quietPadding` round them. */
@Composable
internal fun Quiet(text: String, icon: ImageVector?, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(horizontal = DS.ButtonStyle.quietPadding),
        horizontalArrangement = Arrangement.spacedBy(DS.ButtonStyle.quietGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, Modifier.size(DS.ButtonStyle.quietIcon), ink(Tone.SECONDARY))
        if (text.isNotEmpty()) Label(text, role = TextRole.CAPTION, tone = Tone.SECONDARY)
    }
}

/**
 * A keycap of `face` in its socket `margin` inside the box, its corners `radius`, the ring widening and the cap sinking
 * as `depth` goes from rest to pressed.
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.cap(face: Color, depth: Float, margin: Float = 0f, radius: Float = DS.ButtonStyle.radius.toPx()) {
    drawRoundRect(DS.Colour.hollow, Offset(margin, margin), Size(size.width - 2 * margin, size.height - 2 * margin), CornerRadius(radius))
    val ring = margin + DS.ButtonStyle.ring.toPx()
    val sunk = ring + DS.ButtonStyle.pressInset.toPx() * depth
    val at = Offset(sunk, sunk + DS.ButtonStyle.travel.toPx() * depth)
    val rest = Size(size.width - 2 * ring, size.height - 2 * ring)
    cap(face, at, Size(size.width - 2 * sunk, size.height - 2 * sunk), radius - DS.ButtonStyle.ring.toPx(), depth, rest)
}

/** Laid inside its box `tall` high on whole pixels, as a layout centres a box, the margin alike on every side. */
private fun Modifier.inset(tall: Dp): Modifier = layout { measurable, constraints ->
    val gap = (constraints.maxHeight - tall.roundToPx()).coerceAtLeast(0)
    val inner = measurable.measure(Constraints.fixed(constraints.maxWidth - gap, constraints.maxHeight - gap))
    val by = (gap / 2f).roundToInt()
    layout(constraints.maxWidth, constraints.maxHeight) { inner.place(by, by) }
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

/** A bar's key around the glyph `icon`, drawn at its own size: see the key that takes any glyph. */
@Composable
fun IconButton(
    icon: ImageVector,
    help: String,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.REGULAR,
    enabled: Boolean = true,
    lit: Boolean = false,
    state: String? = null,
    felt: Word? = Word.TICK,
    caption: String = help,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    clicked: () -> Unit,
) = IconButton(help, { ink -> Glyph(icon, ink = ink) }, modifier, size, enabled, lit, state, felt, caption, interaction, clicked)

/** A quiet key: its words in grey, its glyph before them if any, a thumb's height, the hand's veil under the finger. */
@Composable
fun TextKey(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    clicked: () -> Unit,
) {
    val pressed by interaction.collectIsPressedAsState()
    val veil by fade(enabled && pressed)
    Box(
        modifier
            .height(DS.Touch.target)
            .clip(RoundedCornerShape(DS.Corner.well))
            .background(DS.Colour.pressed.copy(alpha = DS.Colour.pressed.alpha * veil))
            .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = clicked)
            .padding(horizontal = DS.Space.s)
            .alpha(if (enabled) 1f else DS.State.disabled),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, Modifier.size(DS.ExportStyle.chipGlyph), DS.Ink.secondary)
            Label(text, role = TextRole.CAPTION, tone = Tone.SECONDARY)
        }
    }
}

/**
 * Whether a key's work shows: only past `workingDelayMs`, then for `workingLeastMs` at least, so a short wait never
 * blinks a spinner.
 */
@Composable
fun shownWorking(busy: Boolean): Boolean {
    var shown by remember { mutableStateOf(false) }
    var since by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    LaunchedEffect(busy) {
        if (busy) {
            delay(DS.ButtonStyle.workingDelayMs)
            since = android.os.SystemClock.uptimeMillis()
            shown = true
        } else if (shown) {
            delay(maxOf(0L, DS.ButtonStyle.workingLeastMs - (android.os.SystemClock.uptimeMillis() - since)))
            shown = false
        }
    }
    return shown
}
