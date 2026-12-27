package fr.courtillon.onimobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.ConversionsStyle
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Spinner
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.TrinilPaths
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.doseIcon
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.ink
import fr.courtillon.onimobile.ds.itemPress
import fr.courtillon.onimobile.ds.shownWorking
import fr.courtillon.onimobile.ds.squircle
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.ds.trinilAt
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Tie
import fr.courtillon.onimobile.roll.conversionName
import kotlin.math.max
import kotlin.math.roundToInt
import uniffi.oni_mobile_ffi.Act

/** Whether the open effect shows its choices in a row of the photo's own pictures: a negative's conversion. */
internal fun picturesConversions(open: Effect?): Boolean = open == Effect.Conversion

/**
 * A negative's conversions (owner's call, 2026-12-24), the open photo in each swatch as that conversion would lay it, `tall`
 * high: a tap lays it at once, the row staying under the finger. All stand in view side by side where the row has the room.
 */
@Composable
internal fun ConversionRow(m: RollModel, shown: Boolean, tall: Dp, modifier: Modifier = Modifier) {
    val offered = m.photo?.conversions.orEmpty()
    val names = offered.map { stringResource(conversionName(it)) }
    val haptics = LocalHaptics.current
    LaunchedEffect(shown, m.photo?.index, m.repictured) { if (shown) m.pictureConversions() }
    val late = shownWorking(m.picturing != null)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = ConversionsStyle.wide(maxWidth, tall, offered.size)
        SwatchRow(rememberLazyListState(), offered, { it }, offered.indexOf(m.whitesLit).takeIf { it >= 0 }, shown, wide, tall, ends = DS.Space.none) { i, w, place, ringed ->
            ConversionSwatch(m.picturedOn(w), names[i], i, offered.size, w == m.whitesLit, wide, tall, place, ringed, working = late && m.picturing == w) {
                if (shown && w != m.whitesLit) {
                    haptics.tick()
                    m.convert(w)
                }
            }
        }
    }
}

/** How many lines `name` takes in a swatch `wide` across: its veil stands no taller. */
@Composable
private fun nameLines(name: String, wide: Dp): Int {
    val style = rowLabel(textStyle(TextRole.CAPTION, Tone.INK, centred = true))
    val measurer = rememberTextMeasurer(0)
    val room = with(LocalDensity.current) { (wide - ConversionsStyle.nameSide * 2).roundToPx() }
    return remember(name, style, room) { measurer.measure(name, style, constraints = Constraints(maxWidth = room)).lineCount.coerceIn(1, ToolsStyle.labelLines) }
}

/** The narrowest a swatch of a scrolling row `tall` high stands in `room` for each of `names` to be read whole: two alike to their last word are told apart. */
@Composable
internal fun nameWide(names: List<String>, room: Dp, tall: Dp): Dp {
    val style = rowLabel(textStyle(TextRole.CAPTION, Tone.INK, centred = true))
    val measurer = rememberTextMeasurer(0)
    val density = LocalDensity.current
    return remember(names, style, room, tall, density) {
        val whole = { wide: Dp ->
            val within = Constraints(maxWidth = with(density) { (wide - ConversionsStyle.nameSide * 2).roundToPx() })
            names.all { measurer.measure(it, style, constraints = within).lineCount <= ToolsStyle.labelLines }
        }
        ConversionsStyle.widths(room, tall).let { all -> all.firstOrNull(whole) ?: all.last() }
    }
}

/**
 * One look: the photo it makes fills the swatch, coming in as it is drawn on the swatches' ground, its name on it over a light
 * veil, the mark there while its first picture is `working`; `dose` names what a second tap opens. `cornered`, the photo is
 * seen close at its top left corner, where its edge lies.
 */
@Composable
internal fun ConversionSwatch(
    picture: ImageBitmap?, name: String, i: Int, n: Int, chosen: Boolean, wide: Dp, tall: Dp, modifier: Modifier, ringed: () -> Boolean, dose: String? = null, working: Boolean = false, cornered: Boolean = false, picked: () -> Unit,
) {
    val s = ConversionsStyle
    val lit = fade(chosen)
    val held = animateChrome(if (chosen) 1f else 0f)
    val drawn = fade(picture != null)
    val dosed = fade(dose != null)
    val worked = fade(working && picture == null)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    val position = stringResource(R.string.effect_position, i + 1, n)
    val lines = nameLines(name, wide)
    val label = with(LocalDensity.current) { DS.Type.caption.lineHeight.toDp() * lines }
    val halo = with(LocalDensity.current) { Shadow(s.nameHaloInk, blurRadius = s.nameHalo.toPx()) }
    Box(
        modifier
            .size(wide, tall)
            .drawBehind {
                // Gone under a whole picture, the chosen one's then parted from its ring by the dark behind.
                if (drawn.value < 1f) swatchGround(size)
                if (picture != null) covering(picture, (s.inset + s.held * held.value).toPx(), press.held, (label + s.nameFoot).toPx(), drawn.value, cornered)
                if (ringed() && lit.value > 0f) swatchRing(Offset.Zero, size, lit.value)
            }
            .clickable(interaction, null, onClick = picked)
            .clearAndSetSemantics {
                role = Role.RadioButton
                selected = chosen
                contentDescription = "$name, $position"
                collectionItemInfo = CollectionItemInfo(0, 1, i, 1)
                onClick(dose) { picked(); true }
            },
    ) {
        Box(
            Modifier
                .size(wide, tall - label - s.nameFoot)
                .graphicsLayer { scaleX = press.held; scaleY = press.held },
            contentAlignment = Alignment.Center,
        ) {
            if (worked.value > 0f) Spinner(
                // Not cut to its box as it fades: the mark opens past it.
                Modifier.graphicsLayer { alpha = worked.value; compositingStrategy = CompositingStrategy.ModulateAlpha },
                move = moveOf(Act.CONVERTING),
            )
            Box(
                Modifier.size(s.dose).graphicsLayer {
                    alpha = dosed.value
                    scaleX = s.doseFrom + (1f - s.doseFrom) * dosed.value
                    scaleY = scaleX
                }.background(DS.Colour.ground.copy(alpha = s.doseVeil), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(doseIcon(s.doseIcon), Modifier.size(s.doseIcon), DS.Colour.ink) }
        }
        BasicText(
            name,
            Modifier.align(Alignment.BottomCenter).padding(start = s.nameSide, end = s.nameSide, bottom = s.nameFoot).height(label).wrapContentHeight(Alignment.Bottom, unbounded = true),
            style = rowLabel(textStyle(TextRole.CAPTION, Tone.INK, centred = true)).copy(shadow = halo),
            maxLines = ToolsStyle.labelLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** `picture` more than filling the swatch about its middle, or from its corner where `cornered`, `inset` off its sides and `scale` of itself, veiled from over its name, `named` high. */
private fun DrawScope.covering(picture: ImageBitmap, inset: Float, scale: Float, named: Float, alpha: Float, cornered: Boolean) {
    val s = ConversionsStyle
    val box = Size(size.width - inset * 2, size.height - inset * 2).times(scale).let { Rect(Offset(center.x - it.width / 2, center.y - it.height / 2), it) }
    val k = max(box.width / picture.width, box.height / picture.height) * if (cornered) s.cornered else s.closer
    val cut = Size(box.width / k, box.height / k)
    val corner = (s.corner + s.inset).toPx() - inset
    clipPath(squircle(box, minOf(corner, box.minDimension / 2))) {
        drawImage(
            picture,
            if (cornered) IntOffset.Zero else IntOffset(((picture.width - cut.width) / 2).roundToInt(), ((picture.height - cut.height) / 2).roundToInt()),
            IntSize(cut.width.roundToInt(), cut.height.roundToInt()),
            IntOffset(box.left.roundToInt(), box.top.roundToInt()),
            IntSize(box.width.roundToInt(), box.height.roundToInt()),
            alpha = alpha,
            filterQuality = FilterQuality.Medium,
        )
        val whole = size.height - named
        val veil = Brush.verticalGradient(s.veil, whole - s.veilRise.toPx(), whole)
        drawRect(veil, box.topLeft, box.size, alpha = alpha)
    }
}

/**
 * The chain, a tool's key while the Conversion is `open`: held down and whole while the photo stands on its roll's reading,
 * parted once a tap put it on its own, a plus while the roll can still be read together. The tools make room for it as it comes.
 */
@Composable
internal fun TieKey(m: RollModel, open: Boolean) {
    val haptics = LocalHaptics.current
    val share = animateChrome(if (open && m.tie != null) 1f else 0f)
    val there by remember(share) { derivedStateOf { share.value > 0f } }
    val tie = m.tie ?: Tie.OFFERED
    if (!there) return
    val help = stringResource(when (tie) { Tie.LINKED -> R.string.tie_unlink; Tie.ALONE -> R.string.tie_link; Tie.OFFERED -> R.string.accuracy_title })
    Box(Modifier.growing { share.value }) {
        Button(
            "", help = help, size = ButtonSize.COMPACT, kind = ButtonKind.NEUTRAL, on = tie == Tie.LINKED, enabled = open && m.live,
            state = stringResource(if (tie == Tie.LINKED) R.string.tie_linked else R.string.tie_alone),
            face = { tone ->
                Handover(tie, align = Alignment.Center) {
                    val path = when (it) { Tie.LINKED -> TrinilPaths.LINK; Tie.ALONE -> TrinilPaths.LINK_UNLINKED; Tie.OFFERED -> TrinilPaths.LINK_ADD }
                    Icon(trinilAt(path, DS.ButtonStyle.icon), Modifier.size(DS.ButtonStyle.icon), ink(tone))
                }
            },
        ) {
            haptics.tick()
            m.retie()
        }
    }
}
