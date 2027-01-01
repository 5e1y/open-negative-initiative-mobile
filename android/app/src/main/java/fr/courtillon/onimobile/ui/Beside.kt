package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.BlobStyle
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Spinner
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.TrinilPaths
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.mirrorIcon
import fr.courtillon.onimobile.ds.shownWorking
import fr.courtillon.onimobile.ds.shrinks
import fr.courtillon.onimobile.ds.trinilAt
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import uniffi.oni_mobile_ffi.Act
import uniffi.oni_mobile_ffi.Key

/** A key standing beside the open face, never on it: a slider's own (Auto), the mirror and the quarter turn, the window's reset, the black's. */
internal sealed interface Beside {
    data class Auto(val id: String) : Beside
    data object Mirror : Beside
    data object Quarter : Beside
    data object Refit : Beside
    data object Why : Beside
    data object Skip : Beside
    data object Lay : Beside
    data object Finish : Beside
}

/**
 * What stands beside `e` once open, from the face to Done; a slider whose keys have a swatch of their own has none here.
 * On its side (`row`) no Done stands there, so the black's check and the crop's come with their keys.
 */
internal fun beside(m: RollModel, e: Effect?, effects: List<Effect>, row: Boolean = false): List<Beside> = when (e) {
    Effect.Base -> listOfNotNull(Beside.Why, Beside.Skip.takeIf { m.photo?.awaitingBase == true }, Beside.Lay.takeIf { row })
    Effect.Crop -> listOfNotNull(Beside.Mirror, Beside.Quarter, Beside.Finish.takeIf { row })
    Effect.Frame -> listOf(Beside.Refit)
    else -> e?.onBlob()?.keys.orEmpty().takeIf { effects.none { it is Effect.KeysOf && it.slider.id == e?.key } }.orEmpty().map { Beside.Auto(it.id) }
}

/** The key `b` in Done's own shape (owner's call, 2026-12-24), on the face's quieter ground so Done stays the one that closes. */
@Composable
internal fun BesideKey(m: RollModel, b: Beside, effects: List<Effect>, asks: ZoneAsks, modifier: Modifier, enabled: Boolean = true) {
    when (b) {
        is Beside.Auto -> effects.firstNotNullOfOrNull { e -> e.onBlob()?.keys?.firstOrNull { it.id == b.id } }?.let { AutoKey(m, it, enabled, modifier) }
        Beside.Mirror -> MirrorKey(m, enabled, modifier)
        Beside.Quarter -> TurnKey(m, enabled, modifier)
        Beside.Refit -> {
            val said = stringResource(R.string.window_reset)
            TierKey(DS.Colour.surface, enabled, { m.resetWindow() }, modifier.semantics { contentDescription = said }) {
                Icon(Icons.reset, Modifier.size(ToolsStyle.doneGlyph), DS.Colour.ink)
            }
        }
        Beside.Why -> {
            val said = stringResource(R.string.flat_why)
            TierKey(DS.Colour.surface, enabled, { asks.why() }, modifier.semantics { contentDescription = said }) {
                Icon(Icons.info, Modifier.size(ToolsStyle.doneGlyph), DS.Colour.ink2)
            }
        }
        Beside.Skip -> {
            val said = stringResource(R.string.skip_base)
            TierKey(DS.Colour.surface, enabled && !m.basing, {
                m.cancelPoint()
                m.skipBase()
            }, modifier.semantics { contentDescription = said }) {
                Label(stringResource(R.string.skip_short), Modifier.padding(horizontal = ToolsStyle.keySide).shrinks(), role = TextRole.CAPTION, tone = Tone.INK, centred = true)
            }
        }
        Beside.Finish -> {
            val said = stringResource(R.string.crop_done)
            TierKey(DS.Colour.control, enabled, { m.cropping.done() }, modifier.semantics { contentDescription = said }) {
                Icon(Icons.check, Modifier.size(ToolsStyle.doneGlyph), DS.Colour.ink)
            }
        }
        Beside.Lay -> {
            val said = stringResource(R.string.base_confirm_here)
            TierKey(DS.Colour.control, enabled, { m.dropPoint() }, modifier.semantics { contentDescription = said }) {
                Icon(Icons.check, Modifier.size(ToolsStyle.doneGlyph), DS.Colour.ink)
            }
        }
    }
}

/** A slider's own key, ringed while the photo stands on what it laid; its reading shows once it lasts. */
@Composable
private fun AutoKey(m: RollModel, k: Key, enabled: Boolean, modifier: Modifier) {
    val haptics = LocalHaptics.current
    val lit = fade(k.pressed)
    val working = shownWorking(m.pressing == k.id)
    TierKey(DS.Colour.surface, enabled, {
        haptics.tick()
        m.press(k.id)
    }, modifier.semantics { selected = k.pressed; contentDescription = k.label }, ringed = { lit.value }) {
        if (working) Spinner(move = moveOf(Act.MEASURING))
        else Label(k.label, Modifier.padding(horizontal = ToolsStyle.keySide).shrinks(), role = TextRole.CAPTION, tone = if (k.pressed) Tone.INK else Tone.INK2, centred = true)
    }
}

/** The key turning the photo and its crop over, left to right, ringed while it stands mirrored. */
@Composable
private fun MirrorKey(m: RollModel, enabled: Boolean, modifier: Modifier) {
    val haptics = LocalHaptics.current
    val said = stringResource(R.string.mirror)
    val live = m.cropping.opened != null
    val on = (m.photo?.mirrored == true) != m.cropping.mirrored
    val lit = fade(on)
    TierKey(DS.Colour.surface, enabled && live, {
        haptics.tick()
        m.cropping.mirror()
    }, modifier.semantics { selected = on; contentDescription = said }, ringed = { lit.value }) {
        Icon(mirrorIcon(ToolsStyle.doneGlyph), Modifier.size(ToolsStyle.doneGlyph), if (live) DS.Colour.ink else DS.Colour.inkOff)
    }
}

/** The key turning the photo and its crop a quarter clockwise, its glyph turning with it. */
@Composable
private fun TurnKey(m: RollModel, enabled: Boolean, modifier: Modifier) {
    val haptics = LocalHaptics.current
    val said = stringResource(R.string.rotate)
    val live = m.cropping.opened != null
    var turns by remember { mutableIntStateOf(0) }
    val spin by animateChrome(turns * DS.TurnStyle.quarter)
    TierKey(DS.Colour.surface, enabled && live, {
        turns++
        haptics.tick()
        m.cropping.quarter()
    }, modifier.semantics { contentDescription = said }) {
        Icon(trinilAt(TrinilPaths.ROTATE_90, ToolsStyle.doneGlyph), Modifier.graphicsLayer { rotationZ = spin }.size(ToolsStyle.doneGlyph), if (live) DS.Colour.ink else DS.Colour.inkOff)
    }
}

/** The keys beside `e` on its line under the photo, on its side, as tall as the slider there. */
@Composable
internal fun BesideRow(m: RollModel, e: Effect?, effects: List<Effect>, asks: ZoneAsks) {
    Row {
        beside(m, e, effects, row = true).forEach { b ->
            Spacer(Modifier.width(ToolsStyle.deckGap))
            BesideKey(m, b, effects, asks, Modifier.width(ToolsStyle.done).height(BlobStyle.tall))
        }
    }
}
