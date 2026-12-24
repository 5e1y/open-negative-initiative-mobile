package fr.courtillon.onimobile.ds

import androidx.compose.foundation.shape.RoundedCornerShape
import android.view.ViewGroup
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsControllerCompat
import fr.courtillon.onimobile.R
import kotlinx.coroutines.flow.first
import androidx.compose.ui.window.Dialog as Window

/**
 * The card a fault or a question is said on: anchored to the foot over ONI's own scrim, at most `TroubleStyle.maxWidth`
 * wide; in a window of its own so it lies over the system's bars and Back closes it. `content` closes it through `leave`,
 * which runs what it is given once the card has gone; Back and a tap on the scrim close it as `dismissed`.
 */
@Composable
internal fun CardWindow(dismissed: () -> Unit, content: @Composable ColumnScope.(leave: (() -> Unit) -> Unit) -> Unit) {
    val inPlace = LocalDialogInPlace.current
    // In place, as the shots draw it, the card stands at rest from the first frame.
    var shown by remember { mutableStateOf(inPlace) }
    var then by remember { mutableStateOf<(() -> Unit)?>(null) }
    val seen by fade(shown)
    LaunchedEffect(Unit) { shown = true }
    // Once the card has faded away, what it was closed for runs.
    LaunchedEffect(then) {
        val after = then ?: return@LaunchedEffect
        snapshotFlow { seen }.first { it <= 0f }
        after()
    }
    val leave: (() -> Unit) -> Unit = { after ->
        if (then == null) {
            then = after
            shown = false
        }
    }
    val dismiss by rememberUpdatedState(dismissed)
    if (inPlace) return CardLayer(shown, seen, { leave(dismiss) }, leave, content)
    // The card keeps the bars as the screen under it has them: hidden only over the editor on its side.
    val host = LocalView.current
    val barsHidden = remember(host) { ViewCompat.getRootWindowInsets(host)?.isVisible(WindowInsetsCompat.Type.statusBars()) == false }
    Window(
        onDismissRequest = { leave(dismiss) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window ?: return@SideEffect
            // The whole window under ONI's scrim, never the system's dim; bars hidden under it as they were.
            window.setDimAmount(0f)
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (barsHidden) bars.hide(WindowInsetsCompat.Type.systemBars())
        }
        CardLayer(shown, seen, { leave(dismiss) }, leave, content)
    }
}

@Composable
private fun CardLayer(
    shown: Boolean,
    seen: Float,
    away: () -> Unit,
    leave: (() -> Unit) -> Unit,
    content: @Composable ColumnScope.(leave: (() -> Unit) -> Unit) -> Unit,
) {
    val low by animateChrome(if (shown) 0f else 1f)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = seen }
                .background(DS.TroubleStyle.scrim)
                .pointerInput(Unit) { detectTapGestures { away() } },
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .inCardLane()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = DS.TroubleStyle.margin, end = DS.TroubleStyle.margin, top = DS.TroubleStyle.margin, bottom = DS.TroubleStyle.lift)
                .widthIn(max = DS.TroubleStyle.maxWidth)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = low * DS.TroubleStyle.rise * size.height
                    alpha = seen
                }
                .drawBehind { hush(DS.TroubleStyle.hush.toPx(), DS.TroubleStyle.margin.toPx()) }
                .veil(DS.TroubleStyle.radius)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(DS.TroubleStyle.padding),
        ) {
            // The card holds the one accent it gives back to the screen once closed.
            CompositionLocalProvider(LocalAccentHeld provides false) { content(leave) }
        }
    }
}

/** The ground deepening over half of `band` above the card, whole over the rest, so nothing behind peeks out at its edge. */
private fun DrawScope.hush(band: Float, side: Float) {
    val clear = DS.Colour.ground.copy(alpha = 0f)
    val below = DS.TroubleStyle.radius.toPx()
    drawRect(
        Brush.verticalGradient(0f to clear, band / 2 / (band + below) to DS.Colour.ground, startY = -band, endY = below),
        topLeft = Offset(-side, -band),
        size = Size(size.width + 2 * side, band + below),
    )
}

/** A card's title: a heading TalkBack lands on as the card comes. */
@Composable
internal fun CardTitle(title: String) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Label(title, Modifier.semantics { heading() }.focusRequester(focus).focusable(), role = TextRole.TITLE, wrap = true)
}

/** A card's words under its title, their lines balanced and the last word never left alone on its line. */
@Composable
internal fun CardWords(words: String, modifier: Modifier = Modifier) {
    val i = words.trimEnd().lastIndexOf(' ')
    val held = if (i > 0) words.substring(0, i) + '\u00A0' + words.substring(i + 1) else words
    BasicText(held, modifier, style = textStyle(TextRole.BODY, Tone.INK2).copy(lineBreak = LineBreak.Heading))
}

/**
 * What went wrong, said whole: its `title`, what is `kept`, then the engine's `reason` folded under Details (open if
 * `details`), the way on as the card's one accent key (`keyLabel`, if any), a `second` way neutral under it, then one row:
 * the log's share for a fault (`onShare`), Close at its end; what the share sends under it.
 */
@Composable
fun TroubleCard(
    title: String,
    kept: String,
    reason: String,
    keyLabel: String?,
    onKey: () -> Unit,
    onClose: () -> Unit,
    onShare: (() -> Unit)?,
    details: Boolean = false,
    second: String? = null,
    onSecond: () -> Unit = {},
) {
    val high = LocalConfiguration.current.screenHeightDp.dp
    val short = high < DS.TroubleStyle.shortWindow
    CardWindow(onClose) { leave ->
        // Short of room, the words above the keys scroll as one from the title; a log opened later is brought into view.
        val words = rememberScrollState()
        Column(Modifier.weight(1f, fill = false).fades(words, DS.TroubleStyle.reasonFade).verticalScroll(words)) {
            CardTitle(title)
            CardWords(kept, Modifier.padding(top = DS.TroubleStyle.keptGap))
            // The engine's own words, in its language, only ever inside the technical fold.
            if (reason.isNotEmpty()) Details(reason, Modifier.padding(top = DS.TroubleStyle.detailsGap), details, stringResource(R.string.ending_technical), low = high < DS.TroubleStyle.lowWindow) {
                if (short && onShare != null) Privacy(Modifier.padding(top = DS.TroubleStyle.keptGap))
            }
        }
        val key = Modifier.fillMaxWidth()
        Spacer(Modifier.height(DS.TroubleStyle.keyGap))
        if (keyLabel != null) Button(keyLabel, key, kind = ButtonKind.ACCENT) { leave(onKey) }
        val apart = if (keyLabel != null) DS.Rhythm.keys else DS.Space.none
        if (second != null) Button(second, key.padding(top = apart), kind = ButtonKind.NEUTRAL) { leave(onSecond) }
        // Every card ends alike: its text keys in one row, then Close, the one closing word.
        Row(
            Modifier.fillMaxWidth().height(DS.TroubleStyle.foot),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onShare != null) TextKey(stringResource(R.string.share_the_log), icon = Icons.share) { onShare() }
            Spacer(Modifier.weight(1f))
            TextKey(stringResource(R.string.close)) { leave(onClose) }
        }
        if (onShare != null && !short) Privacy()
    }
}

/**
 * The one Details of every sheet and card: a disclosure row, its chevron turning as it opens (`open` at first), the
 * engine's own words (if any) unrolled under it with what `under` adds, fewer lines when `low` (a trouble card's short window).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Details(reason: String, modifier: Modifier = Modifier, open: Boolean = false, label: String? = null, low: Boolean = false, under: @Composable () -> Unit = {}) {
    var opened by rememberSaveable { mutableStateOf(open) }
    val turn = animateChrome(if (opened) 180f else 0f)
    val log = remember { BringIntoViewRequester() }
    var asked by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(modifier) {
        // The disclosure row's anatomy (direction §4.6), at the card's own text edge.
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = DS.TroubleStyle.detailsRow)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { opened = !opened; asked = true },
            horizontalArrangement = Arrangement.spacedBy(DS.ValueRowStyle.gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(label ?: stringResource(R.string.details), Modifier.weight(1f), emphasis = true)
            // The right chevron turned a quarter points down, then up once open.
            Icon(Icons.chevronRight, Modifier.size(DS.TroubleStyle.chevron).graphicsLayer { rotationZ = 90f + turn.value }, DS.Colour.ink2)
        }
        Fold(opened) {
            // Opened by the hand, the log follows into view as it unrolls; opened at first, the title keeps the top.
            Column(Modifier.bringIntoViewRequester(log).onSizeChanged { if (asked && opened) scope.launch { log.bringIntoView() } }) {
                if (reason.isNotEmpty()) Reason(reason, if (low) DS.TroubleStyle.shortReasonLines else DS.TroubleStyle.reasonLines)
                under()
            }
        }
    }
}

/** The engine's words in a monospaced caption, selectable, `lines` lines high at most and scrolling past them, faded while more lies under. */
@Composable
private fun Reason(reason: String, lines: Int) {
    val style = DS.Type.log.copy(color = DS.Colour.ink2)
    val tall = with(LocalDensity.current) { (style.lineHeight * lines).toDp() }
    val scroll = rememberScrollState()
    Box(
        Modifier
            .padding(top = DS.Space.xs)
            .fillMaxWidth()
            // A recessed well, so the log reads as the machine's words apart from the person's.
            .background(DS.Colour.ground, RoundedCornerShape(DS.Corner.well))
            .padding(DS.Space.sm)
            .heightIn(max = tall)
            .fades(scroll, DS.Space.none, DS.TroubleStyle.reasonFade)
            .verticalScroll(scroll),
    ) {
        SelectionContainer { BasicText(reason, style = style) }
    }
}

/** What the log's share sends, and what it never does. */
@Composable
private fun Privacy(modifier: Modifier = Modifier) {
    Label(stringResource(R.string.log_privacy), modifier, role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
}
