package fr.courtillon.onimobile.ds

import android.content.res.Configuration
import android.view.ViewGroup
import androidx.compose.foundation.background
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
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
    Window(
        onDismissRequest = { leave(dismiss) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        SideEffect {
            window ?: return@SideEffect
            // The whole window under ONI's scrim, never the system's dim; on its side the bars stay hidden under it.
            window.setDimAmount(0f)
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (wide) bars.hide(WindowInsetsCompat.Type.systemBars())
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
    val low by animateSheet(if (shown) 0f else 1f)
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
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = DS.TroubleStyle.margin, end = DS.TroubleStyle.margin, top = DS.TroubleStyle.margin, bottom = DS.TroubleStyle.lift)
                .widthIn(max = DS.TroubleStyle.maxWidth)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = low * DS.TroubleStyle.rise * size.height
                    alpha = seen
                }
                .veil(DS.TroubleStyle.radius)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(DS.TroubleStyle.padding),
        ) {
            // The card holds the one blue it gives back to the screen once closed.
            CompositionLocalProvider(LocalAccentHeld provides false) { content(leave) }
        }
    }
}

/** A card's title: a heading TalkBack lands on as the card comes. */
@Composable
internal fun CardTitle(title: String) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Label(title, Modifier.semantics { heading() }.focusRequester(focus).focusable(), role = TextRole.HEADING, wrap = true)
}

/** A card's words under its title, their lines balanced and the last word never left alone on its line. */
@Composable
internal fun CardWords(words: String, modifier: Modifier = Modifier) {
    val i = words.trimEnd().lastIndexOf(' ')
    val held = if (i > 0) words.substring(0, i) + '\u00A0' + words.substring(i + 1) else words
    BasicText(held, modifier, style = textStyle(TextRole.BODY, Tone.SECONDARY).copy(lineBreak = LineBreak.Heading))
}

/**
 * What went wrong, said whole: its `title`, what is `kept`, then the engine's `reason` folded under Details (open if
 * `details`), the way on as the card's one blue key (`keyLabel`, a neutral Got it when there is none), Close, and the
 * log's share for a fault (`onShare`) with what it sends.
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
) {
    val short = LocalConfiguration.current.screenHeightDp.dp < DS.TroubleStyle.shortWindow
    CardWindow(onClose) { leave ->
        CardTitle(title)
        CardWords(kept, Modifier.padding(top = DS.TroubleStyle.keptGap))
        // The reason gives up its height first when the window is short of room, and scrolls.
        if (reason.isNotEmpty()) Details(reason, Modifier.padding(top = DS.TroubleStyle.detailsGap).weight(1f, fill = false), details) {
            if (short && onShare != null) Privacy(Modifier.padding(top = DS.TroubleStyle.keptGap))
        }
        val key = Modifier.fillMaxWidth().height(DS.TroubleStyle.key)
        Spacer(Modifier.height(DS.TroubleStyle.keyGap))
        if (keyLabel != null) Button(keyLabel, key, kind = ButtonKind.ACCENT) { leave(onKey) }
        else Button(stringResource(R.string.got_it), key, kind = ButtonKind.KEYCAP) { leave(onClose) }
        if (keyLabel != null || onShare != null) Row(
            Modifier.fillMaxWidth().height(DS.TroubleStyle.foot),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (keyLabel != null) TextKey(stringResource(R.string.close), tone = Tone.PRIMARY) { leave(onClose) }
            Spacer(Modifier.weight(1f))
            if (onShare != null) TextKey(stringResource(R.string.share_the_log), Icons.share) { onShare() }
        }
        if (onShare != null && !short) Privacy()
    }
}

/**
 * The engine's own words folded under Details: its word and a chevron turning down to up as it opens (`open` at first),
 * the words unrolled under it with what `under` adds, a window under 360 dp tall giving them fewer lines.
 */
@Composable
fun Details(reason: String, modifier: Modifier = Modifier, open: Boolean = false, under: @Composable () -> Unit = {}) {
    var opened by rememberSaveable { mutableStateOf(open) }
    val turn by animatePop(if (opened) 180f else 0f)
    val short = LocalConfiguration.current.screenHeightDp.dp < DS.TroubleStyle.shortWindow
    Column(modifier) {
        Row(
            Modifier
                .height(DS.TroubleStyle.detailsRow)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { opened = !opened },
            horizontalArrangement = Arrangement.spacedBy(DS.Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(stringResource(R.string.details), tone = Tone.SECONDARY)
            // The right chevron turned a quarter points down, then up once open.
            Icon(Icons.chevronRight, Modifier.size(DS.TroubleStyle.chevron).rotate(90f + turn), DS.Ink.secondary)
        }
        Fold(opened) {
            Column {
                Reason(reason, if (short) DS.TroubleStyle.shortReasonLines else DS.TroubleStyle.reasonLines)
                under()
            }
        }
    }
}

/** The engine's words, selectable, `lines` whole lines high at most and scrolling past them, their foot faded while more lies under. */
@Composable
private fun Reason(reason: String, lines: Int) {
    val style = textStyle(TextRole.BODY, Tone.SECONDARY)
    val tall = with(LocalDensity.current) { (style.lineHeight * lines).toDp() }
    val scroll = rememberScrollState()
    Box(
        Modifier
            .fillMaxWidth()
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
    Label(stringResource(R.string.log_privacy), modifier, role = TextRole.MICRO, tone = Tone.TERTIARY, wrap = true)
}

/** A key that is its words alone, a glyph before them if any, the foot's whole height under the finger. */
@Composable
private fun TextKey(text: String, glyph: ImageVector? = null, tone: Tone = Tone.SECONDARY, clicked: () -> Unit) {
    Row(
        Modifier
            .fillMaxHeight()
            .widthIn(min = DS.Touch.target)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = clicked),
        horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) Icon(glyph, Modifier.size(DS.TroubleStyle.shareGlyph), ink(tone))
        BasicText(text, style = textStyle(TextRole.BODY, tone), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
