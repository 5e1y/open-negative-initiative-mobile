package fr.courtillon.onimobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FlatDiagramStyle
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.safeBottom
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

/** The trade's word after the caption's plain ones: a filled capsule on the caption's line, no line round it. */
@Composable
fun FlatTag(modifier: Modifier = Modifier) {
    val st = FlatDiagramStyle
    Box(
        modifier.heightIn(min = st.tagHeight).background(DS.Colour.raised, CircleShape).padding(horizontal = st.tagPadding),
        contentAlignment = Alignment.Center,
    ) { Label(stringResource(R.string.flat_tag), role = TextRole.CAPTION, tone = Tone.TERTIARY) }
}

/**
 * What the photo of the light does, drawn: uneven light, an arrow, even light. With `none` chosen the right tile turns
 * back to uneven and the arrow dims. One drawing, scaled to the room it is given and centred in it.
 */
@Composable
fun FlatDiagram(none: Boolean, modifier: Modifier = Modifier) {
    val st = FlatDiagramStyle
    // The first frame stands on its target: only a change of the choice hands over.
    val uneven by animateFloatAsState(if (none) 1f else 0f, tween(st.handoverMs, easing = LinearOutSlowInEasing), label = "flat")
    val said = stringResource(if (none) R.string.flat_diagram_none else R.string.flat_diagram)
    Canvas(modifier.size(st.width, st.height).semantics { contentDescription = said; role = Role.Image }) {
        val scale = min(size.width / st.width.toPx(), size.height / st.height.toPx())
        // Whole pixels, so the tiles' edges are sharp and the arrow lies centred between them.
        val tile = Size(round(st.tileWidth.toPx() * scale), round(st.tileHeight.toPx() * scale))
        val gap = round(st.tileGap.toPx() * scale)
        val left = Offset(round((size.width - 2 * tile.width - gap) / 2), round((size.height - tile.height) / 2))
        val right = left + Offset(tile.width + gap, 0f)
        val corner = CornerRadius(st.tileRadius.toPx() * scale)
        // The fall-off reaches its darkest grey at the tile's corners exactly.
        val vignette = { at: Offset ->
            Brush.radialGradient(listOf(st.centre, st.corner), at + Offset(tile.width / 2, tile.height / 2), hypot(tile.width, tile.height) / 2)
        }
        drawRoundRect(vignette(left), left, tile, corner)
        drawRoundRect(st.even, right, tile, corner)
        if (uneven > 0f) drawRoundRect(vignette(right), right, tile, corner, alpha = uneven)

        val ink = lerp(st.arrow, st.arrowOff, uneven)
        val stroke = st.arrowStroke.toPx() * scale
        val middle = Offset(left.x + tile.width + gap / 2, left.y + tile.height / 2)
        val tail = middle - Offset(st.arrowLength.toPx() * scale / 2, 0f)
        val tip = middle + Offset(st.arrowLength.toPx() * scale / 2, 0f)
        val head = st.arrowHead.toPx() * scale
        drawLine(ink, tail, tip, stroke, StrokeCap.Round)
        drawLine(ink, tip, tip + Offset(-head, -head), stroke, StrokeCap.Round)
        drawLine(ink, tip, tip + Offset(-head, head), stroke, StrokeCap.Round)
    }
}

/**
 * The flat-field in plain words: two sentences ending on a bright Optional, the key Why? under them and the diagram
 * beside, which follows the choice. `wide`, a phone on its side, keeps the words alone: the diagram is on the sheet.
 */
@Composable
fun FlatNote(m: RollModel, wide: Boolean, why: () -> Unit) {
    val st = FlatDiagramStyle
    val none = m.flat == null
    // Large type or a narrow screen gives the words the whole line, the diagram under them.
    val under = !wide && (LocalDensity.current.fontScale >= st.largeType || LocalConfiguration.current.screenWidthDp.dp < st.narrow)
    val note = stringResource(R.string.flat_note)
    val optional = stringResource(R.string.flat_optional)
    val words = remember(note, optional) {
        buildAnnotatedString {
            append(note)
            append(' ')
            withStyle(SpanStyle(color = DS.Ink.primary, fontWeight = FontWeight.Medium)) { append(optional) }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(st.beside)) {
        Column(Modifier.weight(1f)) {
            BasicText(words, style = textStyle(TextRole.BODY, Tone.SECONDARY))
            if (under) FlatDiagram(none, Modifier.padding(top = st.under))
            WhyKey(if (under) Modifier.padding(top = st.under) else Modifier, why)
        }
        if (!wide && !under) FlatDiagram(none)
    }
}

/** Why?: a key of words alone, a finger's height, ticking as it goes down and dimmed while held. */
@Composable
private fun WhyKey(modifier: Modifier, pressed: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val haptics = LocalHaptics.current
    LaunchedEffect(down) { if (down) haptics.tick() }
    Box(
        modifier
            .heightIn(min = DS.Touch.target)
            .widthIn(min = DS.Touch.target)
            .clickable(touch, null, role = Role.Button, onClick = pressed),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Home's own question's form, underlined: a bare bold word read as a stray title.
        BasicText(stringResource(R.string.flat_why), style = textStyle(TextRole.CAPTION, if (down) Tone.TERTIARY else Tone.SECONDARY).copy(textDecoration = TextDecoration.Underline))
    }
}

/** The sheet's body: the diagram drawn larger, on the roll's own choice, then why, how and that it is optional. */
@Composable
fun FlatWhy(m: RollModel, modifier: Modifier = Modifier) {
    val st = FlatDiagramStyle
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(st.paragraph)) {
        FlatDiagram(m.flat == null, Modifier.size(st.bigWidth, st.bigHeight).align(Alignment.CenterHorizontally))
        for (paragraph in listOf(R.string.flat_why_1, R.string.flat_why_2, R.string.flat_why_3)) Note(stringResource(paragraph))
    }
}

/** Why? opened over the step. */
@Composable
fun FlatWhySheet(m: RollModel, closed: () -> Unit) {
    WhySheet(stringResource(R.string.flat_why_title), closed) { FlatWhy(m) }
}

/**
 * The sheet Why? rises on until the design system has a sheet of its own: a veil on the dimmed step, closed by Back, a
 * tap on the dim or a drag down past `dismiss` of its height.
 */
@Composable
private fun WhySheet(title: String, closed: () -> Unit, content: @Composable () -> Unit) {
    val st = FlatDiagramStyle
    val close by rememberUpdatedState(closed)
    BackHandler { close() }
    var drop by remember { mutableFloatStateOf(0f) }
    var tall by remember { mutableIntStateOf(0) }
    val pull = remember {
        object : NestedScrollConnection {
            // A drag back up raises the sheet before its words scroll.
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (drop <= 0f || available.y >= 0f) return Offset.Zero
                val to = max(drop + available.y, 0f)
                return Offset(0f, to - drop).also { drop = to }
            }

            // What the words leave of a drag down takes the sheet with it.
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                drop += available.y
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drop <= 0f) return Velocity.Zero
                if (drop > tall * st.dismiss) close()
                else animate(drop, 0f, animationSpec = tween(DS.Motion.quickMs.toInt())) { value, _ -> drop = value }
                return available
            }
        }
    }
    val radius = DS.SheetStyle.radius
    Box(
        Modifier.fillMaxSize().background(DS.Colour.scrim).pointerInput(Unit) { detectTapGestures { close() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = st.sheetWidth)
                .fillMaxWidth()
                .offset { IntOffset(0, drop.roundToInt()) }
                .onSizeChanged { tall = it.height }
                .veil(radius, docked = true)
                .clip(RoundedCornerShape(topStart = radius, topEnd = radius))
                .pointerInput(Unit) { detectTapGestures { } }
                .nestedScroll(pull)
                .verticalScroll(rememberScrollState())
                .safeBottom()
                .padding(DS.SheetStyle.padding),
            verticalArrangement = Arrangement.spacedBy(DS.SheetStyle.gap),
        ) {
            Label(title, role = TextRole.HEADING, wrap = true)
            content()
        }
    }
}
