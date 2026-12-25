package fr.courtillon.onimobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.MarkMove
import fr.courtillon.onimobile.ds.StepSaid
import fr.courtillon.onimobile.ds.StepWords
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.settleSize
import fr.courtillon.onimobile.ds.shrinks
import fr.courtillon.onimobile.roll.DustKey
import fr.courtillon.onimobile.roll.DustSaid
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.roundToInt

/** Whether the dust's tool asks the hand to agree to what it found. */
private fun asks(m: RollModel, logic: ToolsLogic) = logic.open == Effect.Dust && m.dusting.key == DustKey.TAKE

/** How much wider than Done the key at the row's right stands, while it takes the dust away. */
@Composable
internal fun dustRoom(m: RollModel, logic: ToolsLogic): Dp {
    val share by animateChrome(if (asks(m, logic)) 1f else 0f)
    return (DS.DustStyle.take - ToolsStyle.done) * share.coerceIn(0f, 1f)
}

/**
 * The key at the row's right while the dust's tool is up, one whatever it does (owner's call, 2026-12-25): a cross while it
 * searches, then ivory, how many defects it takes away, then Done.
 */
@Composable
internal fun DustKeyFace(m: RollModel, logic: ToolsLogic, modifier: Modifier) {
    val d = m.dusting
    val haptics = LocalHaptics.current
    val does = d.key
    val n = d.pending.size
    val live = does != DustKey.TAKE || n > 0
    val lit = fade(does == DustKey.TAKE && n > 0)
    val said = when (does) {
        DustKey.CLOSE -> stringResource(R.string.dust_close)
        DustKey.TAKE -> pluralStringResource(R.plurals.dust_take_all, n, n)
        DustKey.DONE -> stringResource(R.string.effect_done)
    }
    TierKey(lerp(DS.Colour.control, DS.Colour.accent, lit.value), live, {
        if (does != DustKey.TAKE) return@TierKey logic.back()
        haptics.commit()
        // A photo seen close comes back whole first, for each ring to be seen closing.
        d.take(if (atFit(m.zoom?.fitted, m.magnified())) DS.DustStyle.agreeMs else DS.DustStyle.homeMs)
    }, modifier.semantics { contentDescription = said }) {
        Handover(does, Modifier.fillMaxSize(), Alignment.Center) { shown ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (shown) {
                    DustKey.CLOSE -> Icon(Icons.cross, Modifier.size(ToolsStyle.doneGlyph), DS.Colour.ink2)
                    DustKey.DONE -> Icon(Icons.check, Modifier.size(ToolsStyle.doneGlyph), DS.Colour.ink)
                    DustKey.TAKE -> TakeWords(if (does == DustKey.TAKE) n else null)
                }
            }
        }
    }
}

/** What it does over how many, the last count kept while it leaves. */
@Composable
private fun TakeWords(count: Int?) {
    val last = remember { intArrayOf(0) }
    if (count != null) last[0] = count
    val tone = if (last[0] > 0) Tone.ON_ACCENT else Tone.OFF
    Column(Modifier.padding(horizontal = ToolsStyle.keySide), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(stringResource(R.string.dust_take), Modifier.shrinks(), role = TextRole.BODY, tone = tone, emphasis = true)
        Label("${last[0]}", role = TextRole.HEADLINE, tone = tone, figures = true)
    }
}

/** The same key on the phone's side, `tall` high between the cases and the tools, there only while it takes something away. */
@Composable
internal fun DustSideKey(m: RollModel, logic: ToolsLogic, tall: Dp) {
    val share = animateChrome(if (asks(m, logic)) 1f else 0f)
    val there by remember(share) { derivedStateOf { share.value > 0f } }
    if (!there) return
    Box(Modifier.growing { share.value }.padding(end = ToolsStyle.sideRowGutter).width(DS.DustStyle.takeBeside).height(tall)) {
        DustKeyFace(m, logic, Modifier.padding(vertical = ToolsStyle.swatchInset).fillMaxSize())
    }
}

/** What the dust's key says over the row; none, it is a tool's key like the others. */
internal fun speaks(m: RollModel, logic: ToolsLogic): Boolean = logic.open == Effect.Dust && m.dusting.run { searching || taking != null || said != null }

/**
 * The dust's key while its tool works: it widens to say the search, then each defect gone, then what was done, `share` of the
 * way from the disc it is at rest; a tap puts the tool down, as the disc does.
 */
@Composable
internal fun DustPill(m: RollModel, logic: ToolsLogic, share: () -> Float) {
    val d = m.dusting
    val now: Any? = if (!speaks(m, logic)) null else if (d.searching) SEARCH else d.taking?.let { GOING } ?: d.said
    val last = remember { arrayOfNulls<Any>(1) }
    if (now != null) last[0] = now
    // The search's last share kept while it leaves, or it would say the reading again.
    val searched = remember { arrayOfNulls<Float>(1) }
    if (d.searching) searched[0] = d.share
    val interaction = remember { MutableInteractionSource() }
    val tall = DS.ButtonStyle.compact
    Box(
        Modifier
            .graphicsLayer { alpha = (share() * ToolsStyle.toolsFade).coerceIn(0f, 1f) }
            .clip(CircleShape)
            .background(DS.ButtonStyle.on)
            .clickable(interaction, null, enabled = now != null, role = Role.Button) { logic.tooled(Effect.Dust) }
            .layout { measurable, c ->
                val p = measurable.measure(Constraints(maxWidth = c.maxWidth, minHeight = tall.roundToPx(), maxHeight = tall.roundToPx()))
                val wide = lerp(tall.toPx(), p.width.toFloat(), share().coerceAtLeast(0f)).roundToInt()
                layout(wide, p.height) { p.place((wide - p.width) / 2, 0) }
            }
            .settleSize(),
        contentAlignment = Alignment.Center,
    ) {
        Handover(last[0], align = Alignment.Center) { what ->
            Box(Modifier.fillMaxHeight().padding(horizontal = DS.DustStyle.pillSide), contentAlignment = Alignment.Center) {
                when (what) {
                    SEARCH -> StepWords(searchSaid(searched[0]))
                    GOING -> d.taking?.let { Said(stringResource(R.string.step_count, it.done, it.total), figures = true) }
                    is DustSaid.Taken -> Said(pluralStringResource(R.plurals.dust_taken, what.count, what.count))
                    DustSaid.Clean -> Said(stringResource(R.string.dust_none))
                }
            }
        }
    }
}

@Composable
private fun Said(words: String, figures: Boolean = false) =
    Label(words, if (figures) Modifier else Modifier.semantics { liveRegion = LiveRegionMode.Polite }, role = TextRole.BODY, tone = Tone.INK, figures = figures)

/** The search as a wait says it: the photo read first, then the share of it searched, lit on the mark's ring. */
@Composable
private fun searchSaid(share: Float?): StepSaid =
    if (share == null) StepSaid(stringResource(R.string.step_reading), move = MarkMove.FILM)
    else StepSaid(stringResource(R.string.dust_search), share = share, move = MarkMove.METER)

/** What the key says that changes as it goes: the search, and the defects going. */
private const val SEARCH = "search"
private const val GOING = "going"
