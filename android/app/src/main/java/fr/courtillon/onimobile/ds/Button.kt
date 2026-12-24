package fr.courtillon.onimobile.ds

import androidx.compose.ui.layout.Layout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Whether the accent is held by a card or a question over the screen: provided at the root, and false again inside them. */
val LocalAccentHeld = staticCompositionLocalOf { false }

/**
 * The keys (direction §4.1): ACCENT, the screen state's one accent, a `cap()` in `accent` with a dark label; NEUTRAL a
 * `cap()` in `control` with `ink`; DESTRUCTIVE a red `cap()` with a `ground` label, on a destructive confirm only; QUIET a
 * text key, its words in `ink2`, a press fill under the finger.
 */
enum class ButtonKind { ACCENT, NEUTRAL, DESTRUCTIVE, QUIET }
/**
 * REGULAR is a commit key, 52 tall; SMALL a bar's pill, 44; COMPACT a compact key, 40; BAR the editor bar's Export, a
 * disc or a pill 44 tall; DOCK the key docked at a screen's foot, a commit; CHIP a key riding a line of words. Every
 * size takes a 48 dp target whatever it draws.
 */
enum class ButtonSize { REGULAR, SMALL, COMPACT, BAR, DOCK, CHIP }

/** The words' ink on a key of `kind`; `inkOff` when it cannot act. */
fun buttonInk(kind: ButtonKind, @Suppress("UNUSED_PARAMETER") on: Boolean, enabled: Boolean = true): Tone = when {
    !enabled -> Tone.OFF
    kind == ButtonKind.ACCENT -> Tone.ON_ACCENT
    kind == ButtonKind.DESTRUCTIVE -> Tone.ON_INK
    kind == ButtonKind.QUIET -> Tone.INK2
    else -> Tone.INK
}

private fun capFace(kind: ButtonKind, enabled: Boolean, neutral: Color = DS.ButtonStyle.neutral): Color = when {
    !enabled -> neutral
    kind == ButtonKind.ACCENT -> DS.ButtonStyle.accent
    kind == ButtonKind.DESTRUCTIVE -> DS.Colour.destructive
    else -> neutral
}

/**
 * A key: a `cap()` sinking under the finger (`interaction`'s press), held down while `on`, given way to a hollow
 * holding its words while `sunk`. `state` is what TalkBack says it holds; `face` draws the words. A key `working` keeps
 * its face and its width, never greyed: the mark turns in its glyph's place, or in its words' where it has none. Disabled, the cap stays and its words turn `inkOff`; `words` sets their ink otherwise (a discard's red text key). A `wide` key's cap fills its width, at a screen's foot.
 */
@Composable
fun Button(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    help: String = text,
    kind: ButtonKind = ButtonKind.NEUTRAL,
    size: ButtonSize = ButtonSize.REGULAR,
    on: Boolean = false,
    enabled: Boolean = true,
    iconAfter: Boolean = false,
    wide: Boolean = false,
    sunk: Boolean = false,
    state: String? = null,
    working: String? = null,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    face: (@Composable (Tone) -> Unit)? = null,
    words: Tone? = null,
    clicked: () -> Unit,
) {
    // While a card or a question holds the screen's one accent, this screen's own accent stands neutral.
    val drawn = if (kind == ButtonKind.ACCENT && LocalAccentHeld.current) ButtonKind.NEUTRAL else kind
    val bar = size == ButtonSize.BAR
    val docked = size == ButtonSize.DOCK
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHaptics.current
    // A tap however short keeps the cap down `holdMs`, so the press is seen.
    var down by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (pressed) down = true else if (down) {
            delay(DS.ButtonStyle.holdMs)
            down = false
        }
    }
    val height = when (size) {
        ButtonSize.REGULAR, ButtonSize.DOCK -> DS.ButtonStyle.height
        ButtonSize.SMALL -> DS.ButtonStyle.smallHeight
        ButtonSize.BAR -> DS.ButtonStyle.barHeight
        ButtonSize.COMPACT, ButtonSize.CHIP -> DS.ButtonStyle.compact
    }
    val pad = when (size) {
        ButtonSize.REGULAR, ButtonSize.DOCK -> DS.ButtonStyle.padding
        else -> DS.ButtonStyle.smallPadding
    }
    val tone = if (sunk) Tone.INK else if (enabled && words != null) words else buttonInk(drawn, on, enabled)
    val commit = size == ButtonSize.REGULAR || docked
    // The whole 48 dp target takes the finger; the face is drawn `height` tall at its middle.
    val target = modifier
        .defaultMinSize(DS.Touch.target, DS.Touch.target)
        .clickable(interaction, null, enabled = enabled, role = Role.Button) {
            if (working != null) return@clickable
            // A commit key is felt as it is let go, once it has been done.
            if (commit && drawn != ButtonKind.QUIET) haptics.commit()
            clicked()
        }
        .semantics {
            contentDescription = working ?: help
            if (state != null) stateDescription = state
        }
    val mark: @Composable () -> Unit = {
        if (icon != null && working != null) Spinner(ink = ink(tone))
        else if (icon != null) Icon(icon, Modifier.size(if (bar && text.isEmpty()) DS.Touch.glyph else DS.ButtonStyle.icon), ink(tone))
    }
    val said = working ?: text
    val words: @Composable () -> Unit = {
        Row(
            Modifier.padding(horizontal = if (text.isEmpty()) 0.dp else pad),
            horizontalArrangement = Arrangement.spacedBy(DS.ButtonStyle.iconGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null && !iconAfter) mark()
            if (face != null) face(tone)
            else if (said.isNotEmpty()) Label(said, role = TextRole.LABEL, tone = tone)
            if (icon != null && iconAfter) mark()
        }
    }
    if (drawn == ButtonKind.QUIET) {
        val fill by fade(enabled && (down || pressed))
        Box(target, contentAlignment = Alignment.Center) {
            Box(
                Modifier.heightIn(min = height).clip(RoundedCornerShape(height / 2)).drawBehind { drawRect(DS.Colour.control, alpha = fill) },
                contentAlignment = Alignment.Center,
            ) { Quiet(said, icon, tone) }
        }
        return
    }
    // A simple key (owner, r31): pressed, its face takes a flat veil; it never sinks or moves.
    val depth by fade(enabled && (down || pressed || on))
    val capColour = if (on) DS.ButtonStyle.on else capFace(drawn, enabled, LocalControlFace.current ?: DS.ButtonStyle.neutral)
    // The cap and the hollow are two layers whose opacities cross, so neither is drawn again on the way.
    val sink by fade(sunk)
    val hollowRadius = DS.ButtonStyle.sunk / 2
    // A key given a width (a screen's or a sheet's foot) has its cap fill it; its height stays its own.
    Seat(target) {
        Box(
            (if (wide) Modifier.widthOnly() else Modifier).heightIn(min = height).defaultMinSize(minWidth = height),
            contentAlignment = Alignment.Center,
        ) {
            if (sink < 1f) Box(
                Modifier.matchParentSize().graphicsLayer { alpha = 1f - sink }.drawBehind {
                    cap(capColour, depth, 0f, this.size.height / 2)
                },
            )
            if (sink > 0f) {
                Box(Modifier.matchParentSize().graphicsLayer { alpha = sink }.inset(DS.ButtonStyle.sunk).hollow(hollowRadius, floor = DS.Colour.hollow))
            }
            // The words keep the key's width under the mark, so nothing beside it moves.
            val at by fade(working != null && icon == null)
            Box(Modifier.graphicsLayer { alpha = 1f - at }) { words() }
            if (working != null && icon == null) Spinner(Modifier.graphicsLayer { alpha = at }, ink = ink(tone))
        }
    }
}

/**
 * A key's face in its 48 dp target, centred: as wide as its words, or as wide as the key is made (a full-width or
 * shared-width key) when that passes the target's own floor.
 */
@Composable
private fun Seat(target: Modifier, face: @Composable () -> Unit) = Layout(face, target) { measurables, c ->
    val wide = if (c.minWidth > DS.Touch.target.roundToPx()) c.minWidth else 0
    val p = measurables.first().measure(c.copy(minWidth = wide, minHeight = 0))
    val (w, h) = maxOf(p.width, c.minWidth) to maxOf(p.height, c.minHeight)
    layout(w, h) { p.place((w - p.width) / 2, (h - p.height) / 2) }
}

/** A text key's face: its glyph, then its words, Body Medium in `tone`, 12 inside its press fill. */
@Composable
internal fun Quiet(text: String, icon: ImageVector?, tone: Tone = Tone.INK2, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(horizontal = DS.Rhythm.rowText),
        horizontalArrangement = Arrangement.spacedBy(DS.ButtonStyle.iconGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, Modifier.size(DS.ButtonStyle.icon), ink(tone))
        // Wrapped and centred when the room runs short, never cut.
        if (text.isNotEmpty()) Label(text, Modifier.weight(1f, fill = false), role = TextRole.LABEL, tone = tone, centred = true, wrap = true)
    }
}

/** A key of `face` in its socket `margin` inside the box, its corners `radius`, veiled as `depth` goes to pressed. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.cap(face: Color, depth: Float, margin: Float = 0f, radius: Float = DS.ButtonStyle.radius.toPx()) {
    drawRoundRect(DS.Colour.hollow, Offset(margin, margin), Size(size.width - 2 * margin, size.height - 2 * margin), CornerRadius(radius))
    val ring = margin + DS.ButtonStyle.ring.toPx()
    val rest = Size(size.width - 2 * ring, size.height - 2 * ring)
    cap(face, Offset(ring, ring), rest, radius - DS.ButtonStyle.ring.toPx(), depth)
}

/** Held to its box's least width only, its own height whatever the box's. */
private fun Modifier.widthOnly(): Modifier = layout { measurable, constraints ->
    val placed = measurable.measure(constraints.copy(minHeight = 0))
    layout(placed.width, placed.height) { placed.place(0, 0) }
}

/** Laid inside its box `tall` high on whole pixels, as a layout centres a box, the margin alike on every side. */
private fun Modifier.inset(tall: Dp): Modifier = layout { measurable, constraints ->
    val gap = (constraints.maxHeight - tall.roundToPx()).coerceAtLeast(0)
    val inner = measurable.measure(Constraints.fixed(constraints.maxWidth - gap, constraints.maxHeight - gap))
    val by = (gap / 2f).roundToInt()
    layout(constraints.maxWidth, constraints.maxHeight) { inner.place(by, by) }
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

/** A text key ("Fermer", "Détails"): Body Medium `ink2`, a 48 dp target, the `control` press fill round its words. */
@Composable
fun TextKey(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    clicked: () -> Unit,
) = Button(text, modifier, icon, kind = ButtonKind.QUIET, size = ButtonSize.COMPACT, enabled = enabled, interaction = interaction, clicked = clicked)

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

/**
 * `ds::glyph_key` (direction §4.2): a 24 dp glyph in a 48 dp target, `ink2` at rest, `ink` pressed, `inkOff` disabled;
 * a long press says its name in a tooltip, or runs `repeat` again and again, sooner each time, as long as it answers a
 * job and the finger stays. With `disc` it lies in Back's own `surface` disc, over what is no bar.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun GlyphKey(
    icon: ImageVector,
    help: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    disc: Boolean = false,
    repeat: (() -> Job?)? = null,
    clicked: () -> Unit,
) {
    val pressed by interaction.collectIsPressedAsState()
    val ink = when {
        !enabled -> DS.Colour.inkOff
        pressed -> DS.Colour.ink
        else -> DS.Colour.ink2
    }
    var named by remember { mutableStateOf(false) }
    LaunchedEffect(named) {
        if (named) {
            delay(DS.ButtonStyle.tipMs)
            named = false
        }
    }
    var running by remember { mutableStateOf(false) }
    val haptics = LocalHaptics.current
    // On a sheet the raised grey is the ground itself: the disc takes the next one, or it would not show.
    val face = if (LocalGround.current == Ground.GROUND) DS.Colour.surface else DS.Colour.control
    val again by rememberUpdatedState(repeat)
    val live by rememberUpdatedState(enabled)
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val s = DS.ButtonStyle
        var wait = s.repeatMs
        try {
            do {
                (again?.invoke() ?: break).also { haptics.tick() }.join()
                delay(wait.toLong())
                wait = maxOf(wait * s.repeatSooner, s.repeatLeastMs)
            } while (pressed && live)
        } finally {
            running = false
        }
    }
    Box(
        modifier
            .size(DS.Touch.target)
            .combinedClickable(
                interaction, null, enabled = enabled, role = Role.Button,
                onLongClick = { if (repeat != null) running = true else named = true }, onClick = clicked,
            )
            .semantics { contentDescription = help },
        contentAlignment = Alignment.Center,
    ) {
        if (disc) Box(Modifier.size(DS.StepHeadStyle.disc).veil(DS.StepHeadStyle.disc / 2, fill = face))
        Icon(icon, Modifier.size(DS.Touch.glyph), ink)
        HoldCaption(help, named)
    }
}

/** `ds::close_disc` (direction §4.3): a 40 dp `control` disc, an 18 dp × in `ink`, a 48 dp target; at a sheet head's end, or as wide as Back's `disc` in its place. */
@Composable
fun CloseDisc(modifier: Modifier = Modifier, enabled: Boolean = true, disc: Dp = DS.Touch.compact, closed: () -> Unit) {
    val help = stringResource(R.string.close)
    Box(
        modifier
            .size(DS.Touch.target)
            .clickable(remember { MutableInteractionSource() }, null, enabled = enabled, role = Role.Button, onClick = closed)
            .semantics { contentDescription = help },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(disc).background(DS.Colour.control, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.cross, Modifier.size(DS.ButtonStyle.closeGlyph), if (enabled) DS.Colour.ink else DS.Colour.inkOff)
        }
    }
}
