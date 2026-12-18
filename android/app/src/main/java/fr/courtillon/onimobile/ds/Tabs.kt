package fr.courtillon.onimobile.ds

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.min

/**
 * `ds::segmented` (direction §4.4): two to four equal choices in the owner's hollow, at least 48 tall and growing with
 * its words, a flat `chosen` face under the one taken (no keycap: keys act, a choice is a state), sliding on CHROME;
 * its words Body Medium `ink`, the others Body `ink2`. A radio group to TalkBack.
 */
@Composable
fun Tabs(names: List<String>, selected: Int, modifier: Modifier = Modifier, enabled: Boolean = true, picked: (Int) -> Unit) =
    Segments(names, selected, modifier, enabled, grouped = true, first = 0, picked = picked)

/**
 * The tabs' body. `grouped`, it is its own radio group and collection; else a row of `Keyset`'s, whose options count
 * from `first` in the whole set.
 */
@Composable
internal fun Segments(
    names: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    grouped: Boolean = true,
    first: Int = 0,
    picked: (Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    val still = reducedMotion()
    // The face's place is an index, read only in draw: a slide redraws, it never recomposes.
    val at = remember { motionShare(selected.coerceAtLeast(0).toFloat()) }
    val last = remember { intArrayOf(selected) }
    LaunchedEffect(selected) {
        val from = last[0]
        last[0] = selected
        if (selected < 0) return@LaunchedEffect
        // Entering from another row it appears where it lands; it never slides across rows.
        if (from < 0 || still) at.snapTo(selected.toFloat()) else at.animateTo(selected.toFloat(), Motion.settle())
    }
    val shown = fade(selected >= 0)
    val n = maxOf(1, names.size)
    val group = if (grouped) Modifier.selectableGroup().semantics { collectionInfo = CollectionInfo(1, names.size) } else Modifier
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = DS.TabsStyle.height)
            .height(IntrinsicSize.Min)
            .then(group)
            .hollow(DS.TabsStyle.radius)
            .padding(DS.TabsStyle.inset)
            .drawBehind {
                val pitch = size.width / n
                val place = if (layoutDirection == LayoutDirection.Rtl) n - 1 - at.value else at.value
                segmentFace(place * pitch, pitch, enabled, shown.value)
            },
    ) {
        Row(Modifier.fillMaxSize()) {
            names.forEachIndexed { i, name ->
                val chosen = i == selected
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            role = Role.RadioButton
                            this.selected = chosen
                            collectionItemInfo = CollectionItemInfo(0, 1, first + i, 1)
                        }
                        .clickable(remember { MutableInteractionSource() }, null, enabled = enabled) {
                            // Another tab taken is a step of the option; the one taken already says nothing.
                            if (!chosen) haptics.tick()
                            picked(i)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Label(
                        name,
                        Modifier.padding(DS.Space.xs),
                        tone = if (!enabled) Tone.OFF else if (chosen) Tone.INK else Tone.INK2,
                        centred = true,
                        emphasis = chosen,
                        wrap = true,
                        lines = 2,
                    )
                }
            }
        }
    }
}

/**
 * A chosen segment's flat face `width` wide at `x`, the whole height: a solid `chosen` fill, no bevel nor shadow; idle,
 * no fill but a hairline `inkOff` outline. Its corner is the hollow's less the inset, at most half its height.
 */
internal fun DrawScope.segmentFace(x: Float, width: Float, enabled: Boolean, alpha: Float) {
    if (alpha <= 0f || width <= 0f) return
    val r = min(DS.TabsStyle.faceRadius.toPx(), size.height / 2)
    if (enabled) {
        drawRoundRect(DS.TabsStyle.face, Offset(x, 0f), Size(width, size.height), CornerRadius(r), alpha = alpha)
    } else {
        val w = DS.TabsStyle.idleStroke.toPx()
        val half = w / 2
        drawRoundRect(
            DS.TabsStyle.idleEdge, Offset(x + half, half), Size(width - w, size.height - w),
            CornerRadius((r - half).coerceAtLeast(0f)), alpha = alpha, style = Stroke(w),
        )
    }
}
