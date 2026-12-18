package fr.courtillon.onimobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Group
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.Phase

/**
 * Where the access card stands: FULL, a first roll's three steps on an empty home; COMPACT, among rolls while access
 * is refused; SHEET, risen for a roll tapped without it.
 */
enum class AccessForm { FULL, COMPACT, SHEET }

/**
 * Access said where it is needed, one card in its three forms (see `AccessForm`): what ONI reads and writes, and, once
 * refused, the system's switch to turn on, drawn. `allow` sends the person to the system's page; `later` sets the
 * sheet aside.
 */
@Composable
fun AccessCard(state: AccessState, form: AccessForm, allow: () -> Unit, modifier: Modifier = Modifier, later: () -> Unit = {}) {
    val refused = state.phase == Phase.REFUSED
    Group(Ground.GROUND, modifier) {
        when (form) {
            AccessForm.FULL -> Column(Modifier.animateContentSize(DS.Spring.settle(IntSize.VisibilityThreshold))) {
                val granted = state.phase == Phase.GRANTED
                StepRow({ Badge(1, granted) }, stringResource(R.string.step_allow), trailing = {
                    // Grey: the docked key, which allows and opens at once, stays the one blue.
                    if (!granted) Button(stringResource(R.string.allow), kind = ButtonKind.KEYCAP, size = ButtonSize.SMALL) { allow() }
                }) {
                    Crossfade(refused, animationSpec = tween(DS.Motion.handoverMs), label = "caption") { told ->
                        Note(stringResource(if (told) R.string.access_refused else R.string.step_allow_note))
                    }
                }
                AnimatedVisibility(refused, enter = fadeIn(tween(DS.Motion.fadeInMs)), exit = fadeOut(tween(DS.Motion.fadeOutMs))) {
                    Picture(state.listed, allow, Modifier.padding(top = DS.Rhythm.row))
                }
                Rule()
                StepRow({ Badge(2, false) }, stringResource(R.string.step_pick)) { Note(stringResource(R.string.open_roll_note)) }
                Rule()
                StepRow({ Badge(3, false) }, stringResource(R.string.step_read)) { Note(stringResource(R.string.step_read_note)) }
            }
            AccessForm.COMPACT -> Column(verticalArrangement = Arrangement.spacedBy(DS.Rhythm.row)) {
                Label(stringResource(R.string.access_refused_title), role = TextRole.SECTION, wrap = true)
                Note(stringResource(R.string.step_allow_note))
                Picture(state.listed, allow)
                Button(stringResource(R.string.open_settings), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT) { allow() }
            }
            AccessForm.SHEET -> Column {
                StepRow(null, stringResource(R.string.access_lost_title)) { Note(stringResource(R.string.access_refused)) }
                Picture(state.listed, allow, Modifier.padding(top = DS.Rhythm.row))
                Rule(inset = false)
                StepRow(null, stringResource(R.string.access_reads)) {}
                Rule(inset = false)
                StepRow(null, stringResource(R.string.access_writes)) {}
                Column(Modifier.padding(top = DS.Rhythm.foot), verticalArrangement = Arrangement.spacedBy(DS.Rhythm.keys)) {
                    Button(stringResource(R.string.open_settings), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT) { allow() }
                    Button(stringResource(R.string.not_now), Modifier.fillMaxWidth()) { later() }
                }
            }
        }
    }
}

/** A step: its `badge`, its title over its `caption`, what it offers `trailing` at its end; never under a finger's row. */
@Composable
private fun StepRow(badge: (@Composable () -> Unit)?, title: String, trailing: @Composable () -> Unit = {}, caption: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = DS.HomeStyle.stepMin).padding(vertical = DS.Rhythm.row),
        horizontalArrangement = Arrangement.spacedBy(DS.Rhythm.row),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (badge != null) Box(Modifier.align(Alignment.Top)) { badge() }
        Column(Modifier.weight(1f), verticalArrangement = Arranged.lines) {
            Label(title, role = TextRole.LABEL, weight = DS.Type.strong, wrap = true)
            caption()
        }
        trailing()
    }
}

/** The hairline between two steps, inset past their badges unless the steps have none. */
@Composable
private fun Rule(inset: Boolean = true) {
    val past = if (inset) Modifier.padding(start = DS.HomeStyle.badge + DS.Rhythm.row) else Modifier
    Box(past.fillMaxWidth().height(DS.Stroke.hairline).background(DS.Colour.separator))
}

/**
 * A step's number in its round; once `checked`, the number drawn over as a check, in the words' ink, the round swelling
 * in as the commit is felt, then its tick.
 */
@Composable
private fun Badge(number: Int, checked: Boolean) {
    val drawn by animateFloatAsState(if (checked) 1f else 0f, tween(DS.Motion.checkMs, easing = EaseOutCubic), label = "check")
    val swell = remember { Animatable(1f) }
    val haptics = LocalHaptics.current
    // Only a check that comes while seen is felt and swells: one already drawn is simply there.
    val first = remember { booleanArrayOf(checked) }
    LaunchedEffect(checked) {
        if (!checked || first[0]) return@LaunchedEffect
        haptics.signature()
        swell.snapTo(DS.HomeStyle.badgeFrom)
        swell.animateTo(1f, DS.Spring.pop())
    }
    Box(
        Modifier.size(DS.HomeStyle.badge).graphicsLayer {
            scaleX = swell.value
            scaleY = swell.value
        }.background(DS.Colour.lifted, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (drawn < 1f) Label("$number", Modifier.alpha(1f - drawn), role = TextRole.LABEL, weight = DS.Type.strong, figures = true)
        if (drawn > 0f) Canvas(Modifier.size(DS.HomeStyle.badgeGlyph)) {
            // The check as the glyph draws it, its short arm first, trimmed to what is drawn so far.
            val unit = size.width / CHECK_SIDE
            val whole = Path().apply {
                moveTo(CHECK[0] * unit, CHECK[1] * unit)
                lineTo(CHECK[2] * unit, CHECK[3] * unit)
                lineTo(CHECK[4] * unit, CHECK[5] * unit)
            }
            val measure = PathMeasure().apply { setPath(whole, false) }
            val part = Path().also { measure.getSegment(0f, measure.length * drawn, it, true) }
            drawPath(part, DS.Ink.primary, style = Stroke(DS.Stroke.emphasis.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** The check's corners on `Icons.check`'s grid, its short arm first. */
private const val CHECK_SIDE = 24f
private val CHECK = floatArrayOf(2.25f, 11.25f, 9f, 17.9f, 21.75f, 5.25f)

/**
 * The switch the system's page holds, drawn as ONI's own, on and still, on the canvas, then where to find it (in the
 * list of every app when the system showed that): one key the width of the card, which opens the page.
 */
@Composable
private fun Picture(listed: Boolean, allow: () -> Unit, modifier: Modifier = Modifier) {
    val help = stringResource(R.string.open_settings)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arranged.lines) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = DS.AccessStyle.picture)
                .clip(RoundedCornerShape(DS.AccessStyle.pictureRadius))
                .background(DS.Colour.ground)
                .padding(horizontal = DS.AccessStyle.pictureInset),
            contentAlignment = Alignment.CenterStart,
        ) {
            // A picture: the switch's own touch and words are the row's, so a tap on it is never dead.
            Box(Modifier.clearAndSetSemantics {}) { Switch(stringResource(R.string.access_switch), on = true) {} }
            Box(
                Modifier.matchParentSize()
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { allow() }
                    .semantics { contentDescription = help },
            )
        }
        Label(stringResource(if (listed) R.string.access_switch_list else R.string.access_switch_hint), role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true)
    }
}
