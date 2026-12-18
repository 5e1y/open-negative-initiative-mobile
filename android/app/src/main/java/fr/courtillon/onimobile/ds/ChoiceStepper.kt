package fr.courtillon.onimobile.ds

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import fr.courtillon.onimobile.R

/**
 * The stepper selector (direction §4.16): ‹ and › at the gutters step to the previous and next option (`back` and
 * `on`, none at an end, where the key reads `inkOff`), the current option between them, its `group` over its `name`
 * and a chevron down; the centre opens the list of every option (`listed`). `said` is what TalkBack reads of it.
 */
@Composable
fun ChoiceStepper(
    name: String,
    group: String?,
    back: (() -> Unit)?,
    on: (() -> Unit)?,
    listed: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    said: String = name,
) {
    val haptics = LocalHaptics.current
    val previous = stringResource(R.string.choice_previous)
    val next = stringResource(R.string.choice_next)
    val all = stringResource(R.string.choice_all)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StepKey(Icons.chevronLeft, previous, if (enabled) back else null)
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .heightIn(min = DS.Touch.target)
                .clickable(remember { MutableInteractionSource() }, null, enabled = enabled) {
                    haptics.tick()
                    listed()
                }
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = said
                    onClick(all) { listed(); true }
                    customActions = listOfNotNull(
                        back?.let { b -> CustomAccessibilityAction(previous) { b(); true } },
                        on?.let { n -> CustomAccessibilityAction(next) { n(); true } },
                        CustomAccessibilityAction(all) { listed(); true },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            // The group stands over the name only where the band holds both lines at this font scale.
            val lines = with(LocalDensity.current) { (DS.Type.caption.lineHeight.value + DS.Type.body.lineHeight.value).sp.toDp() }
            val shown = group?.takeIf { it.isNotBlank() && it != name && lines <= maxHeight }
            Screens(shown to name) { (over, current) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (over != null) Label(over, role = TextRole.CAPTION, tone = Tone.INK2, centred = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(current, Modifier.weight(1f, fill = false), role = TextRole.LABEL, tone = if (enabled) Tone.INK else Tone.OFF, centred = true)
                        Icon(
                            Icons.chevronRight,
                            Modifier.padding(start = DS.Space.xs).size(ToolsStyle.stepperChevron).graphicsLayer { rotationZ = 90f },
                            DS.Colour.ink2,
                        )
                    }
                }
            }
        }
        StepKey(Icons.chevronRight, next, if (enabled) on else null)
    }
}

/** One of the stepper's keys: a glyph in a 48 target, `inkOff` at the end it cannot pass, where a touch says `edge`. */
@Composable
private fun StepKey(glyph: androidx.compose.ui.graphics.vector.ImageVector, help: String, step: (() -> Unit)?) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val ink = if (step == null) DS.Colour.inkOff else if (pressed) DS.Colour.ink else DS.Colour.ink2
    Box(
        Modifier
            .size(DS.Touch.target)
            .clickable(interaction, null, role = Role.Button) {
                if (step == null) haptics.edge() else {
                    haptics.tick()
                    step()
                }
            }
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) { Icon(glyph, Modifier.size(DS.Touch.chevron), ink) }
}

/** Whether every one of `names` fits whole in its cell of one row of `Tabs` `width` wide, at the current font scale. */
@Composable
fun fitsOneRow(names: List<String>, width: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = textStyle(TextRole.LABEL)
    return remember(names, width, density, style) {
        if (names.isEmpty()) return@remember true
        val cell = with(density) { ((width - DS.TabsStyle.inset * 2) / names.size - DS.Space.xs * 2).toPx() }
        names.all { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width <= cell }
    }
}

/** One option of a list sheet: its `group`, its `name`. */
data class Listed(val group: String, val name: String)

/**
 * Every option of a choice in a sheet titled `title`, grouped under their groups' names, the `current` one checked and
 * scrolled to as it opens, each row led by `lead` when given; a pick (`picked`) is the commit and closes it.
 */
@Composable
fun ChoiceList(
    title: String,
    options: List<Listed>,
    current: Int,
    picked: (Int) -> Unit,
    closed: () -> Unit,
    modifier: Modifier = Modifier,
    lead: (@Composable (Int) -> Unit)? = null,
) {
    // A group's title takes one row before its options: the current option's row counts them.
    val rows = remember(options) {
        buildList<Any> {
            options.forEachIndexed { i, o ->
                if (o.group.isNotBlank() && (i == 0 || options[i - 1].group != o.group)) add(o.group)
                add(i)
            }
        }
    }
    // Opened on the row above the current one, so the current row is whole and never under the head's fade.
    val state = rememberLazyListState((rows.indexOf(current) - 1).coerceAtLeast(0))
    LazySheet(title, modifier, kind = SheetKind.DOCKED, closed = closed, state = state) {
        items(rows) { row ->
            if (row is String) Engraved(row, Modifier.fillMaxWidth().padding(top = DS.Rhythm.section, bottom = DS.Rhythm.sectionBelow), role = TextRole.CAPTION)
            else {
                val i = row as Int
                RadioRow(options[i].name, i == current, picture = lead?.let { l -> { l(i) } }) { picked(i) }
            }
        }
    }
}
