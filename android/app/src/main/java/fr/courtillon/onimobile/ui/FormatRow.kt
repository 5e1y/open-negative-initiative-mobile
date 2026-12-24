package fr.courtillon.onimobile.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FrameFormatStyle
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.itemPress
import uniffi.oni_mobile_ffi.FilmFormat

/** What the row offers, in its order: left to the scans first, then from the most common to the rarest. */
private val FORMATS = listOf(null) + FilmFormat.values()

/** A format's name, none being the one its scans tell. */
internal fun formatName(f: FilmFormat?): Int = when (f) {
    null -> R.string.frame_auto
    FilmFormat.FULL -> R.string.frame_full
    FilmFormat.HALF -> R.string.frame_half
    FilmFormat.SIX_FOUR_FIVE -> R.string.frame_six_four_five
    FilmFormat.SIX_SIX -> R.string.frame_six_six
    FilmFormat.SIX_SEVEN -> R.string.frame_six_seven
    FilmFormat.SIX_NINE -> R.string.frame_six_nine
    FilmFormat.PANORAMIC -> R.string.frame_panoramic
}

/** The frame the roll's photos hold, asked of nobody: Auto stands taken, the formats after it for scans that fool it. */
@Composable
internal fun FormatRow(chosen: FilmFormat?, modifier: Modifier = Modifier, pick: (FilmFormat?) -> Unit) {
    val s = FrameFormatStyle
    val said = stringResource(R.string.a11y_frame_format)
    Row(
        modifier.fillMaxWidth().clearsCutout().padding(top = s.over).horizontalScroll(rememberScrollState()).padding(horizontal = s.ends)
            .selectableGroup().semantics {
                contentDescription = said
                collectionInfo = CollectionInfo(1, FORMATS.size)
            },
    ) {
        FORMATS.forEachIndexed { i, f -> key(f) { FormatCell(f, i, f == chosen) { pick(f) } } }
    }
}

/** One format: its outline over its name, both lit once taken, and brought whole into the row. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FormatCell(format: FilmFormat?, i: Int, taken: Boolean, picked: () -> Unit) {
    val s = FrameFormatStyle
    val haptics = LocalHaptics.current
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val press = itemPress(down)
    val lit = fade(taken)
    val place = remember { BringIntoViewRequester() }
    LaunchedEffect(taken) { if (taken) place.bringIntoView() }
    val name = stringResource(formatName(format))
    val whole = if (format == null) stringResource(R.string.a11y_frame_auto) else name
    val clicked = {
        if (!taken) haptics.tick()
        picked()
    }
    Column(
        Modifier.bringIntoViewRequester(place).widthIn(min = s.cell).heightIn(min = DS.Touch.target).clickable(touch, null, onClick = clicked)
            .clearAndSetSemantics {
                role = Role.RadioButton
                selected = taken
                contentDescription = whole
                collectionItemInfo = CollectionItemInfo(0, 1, i, 1)
                onClick { clicked(); true }
            }
            .padding(horizontal = s.pad),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(
            Modifier.size(s.room, s.tall).graphicsLayer { scaleX = press.held; scaleY = press.held }
                .drawBehind { frame(format, lerp(DS.Colour.ink2, DS.Colour.ink, lit.value)) },
        )
        Label(name, role = TextRole.CAPTION, tone = if (taken) Tone.INK else Tone.INK2, emphasis = taken)
    }
}

/** `format`'s outline in the middle of the box, its corners alone where the scans are to tell it. */
private fun DrawScope.frame(format: FilmFormat?, ink: Color) {
    val s = FrameFormatStyle
    val outline = s.outline(format, s.side.toPx())
    val box = Rect(Offset(center.x - outline.width / 2, center.y - outline.height / 2), outline)
    val draw = { scope: DrawScope -> scope.drawRoundRect(ink, box.topLeft, box.size, CornerRadius(s.corner.toPx()), style = Stroke(s.stroke.toPx())) }
    if (format != null) return draw(this)
    val open = Size(outline.width * (1 - 2 * s.corners), outline.height * (1 - 2 * s.corners))
    // The middles of its sides left out, across then down.
    clipRect(center.x - open.width / 2, 0f, center.x + open.width / 2, size.height, ClipOp.Difference) {
        clipRect(0f, center.y - open.height / 2, size.width, center.y + open.height / 2, ClipOp.Difference) { draw(this) }
    }
}
