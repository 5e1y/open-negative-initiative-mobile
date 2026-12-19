package fr.courtillon.onimobile.ds

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import fr.courtillon.onimobile.R
import androidx.compose.ui.platform.LocalConfiguration
import uniffi.oni_mobile_ffi.Readout
import kotlin.math.roundToInt
import fr.courtillon.onimobile.roll.Shown
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.flow.MutableStateFlow
import fr.courtillon.onimobile.ui.decimal

/**
 * The accents the specimen shows: the v3 commit key at rest, pressed and at work, the fault's commit (no typed entry now);
 * then the parts the screens still lay, their accent keys, the bar's Export, the dock, the bands' keys and the access card's.
 */
const val SPECIMEN_ACCENTS = 11

/** A finger held on a control for good: a source that has said `interaction` to whoever listens, and takes no other. */
class Held(interaction: Interaction = PressInteraction.Press(Offset.Zero)) : MutableInteractionSource {
    override val interactions = MutableStateFlow(interaction)
    override suspend fun emit(interaction: Interaction) {}
    override fun tryEmit(interaction: Interaction) = true
}

/** A state's name, small and quiet, over or beside what shows it. */
@Composable
internal fun Name(text: Int, modifier: Modifier = Modifier) = Name(stringResource(text), modifier)

@Composable
internal fun Name(text: String, modifier: Modifier = Modifier) {
    Label(text, modifier, role = TextRole.CAPTION, tone = Tone.INK2)
}

/** The material a shelf shows, said with what it means; a group is a step of the surfaces, no material. */
private fun meaning(material: DS.Material?): Int = when (material) {
    DS.Material.KEYCAP -> R.string.specimen_capped
    DS.Material.HOLLOW -> R.string.specimen_hollowed
    DS.Material.FLAT -> R.string.specimen_flat
    DS.Material.VEIL -> R.string.specimen_veiled
    null -> R.string.specimen_step
}

/** A shelf of the specimen: its name and its material's meaning, if it has one shown, then what it shows. */
@Composable
internal fun Shelf(title: Int, material: DS.Material?, shown: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Label(stringResource(title), role = TextRole.TITLE)
            if (shown) Name(meaning(material))
        }
        content()
    }
}






@Composable
private fun Switches() {
    Shelf(R.string.specimen_switch, DS.Material.HOLLOW) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m)) {
            Column(Modifier.weight(1f)) {
                Switch(stringResource(R.string.specimen_off), false) {}
                Switch(stringResource(R.string.specimen_on), true) {}
                Switch(stringResource(R.string.specimen_half), null) {}
            }
            Column(Modifier.weight(1f)) {
                Switch(stringResource(R.string.specimen_pressed), false, interaction = remember { Held() }) {}
                Switch(stringResource(R.string.specimen_disabled), true, enabled = false) {}
            }
        }
    }
}

/** A slider no hand holds. */
internal object Still : SliderHand {
    override fun grab() {}
    override fun slide(position: Float) {}
    override fun release() {}
    override fun reset() {}
}

@Composable
private fun Sliders() {
    Shelf(R.string.specimen_slider, DS.Material.HOLLOW) {
        val widest = stringResource(R.string.specimen_widest)
        val zero = readout(stringResource(R.string.specimen_zero), EV, widest, atRest = true)
        val plus = readout(stringResource(R.string.specimen_plus), EV, widest)
        // A bipolar slider leans to an end, the engine's word before its bare figure.
        val cold = readout(stringResource(R.string.specimen_minus), widest = widest, lean = stringResource(R.string.specimen_cold))
        Slider(stringResource(R.string.specimen_rest), zero, zero.value, 0.5f, Still, rest = 0.5f)
        Slider(stringResource(R.string.specimen_turned), plus, plus.value, 0.62f, Still, rest = 0.5f, turned = true)
        Slider(
            stringResource(R.string.specimen_bipolar), cold, cold.value, 0.38f, Still,
            fill = SliderFill.Bipolar(DS.Ramp.blue, DS.Ramp.yellow), rest = 0.5f,
        )
        Slider(stringResource(R.string.specimen_disabled), zero, zero.value, 0.5f, Still, enabled = false, rest = 0.5f)
    }
}





/** A stand-in for a negative's warm base under a float. */
internal val photo = Brush.linearGradient(listOf(DS.Ramp.yellow, DS.Ramp.red, DS.Colour.ground))




















/** The four words with their names, in the order the grammar lists them. */
private val words = listOf(
    Word.TICK to R.string.specimen_tick, Word.REST to R.string.specimen_rest_word,
    Word.EDGE to R.string.specimen_edge, Word.COMMIT to R.string.specimen_commit,
)

/** The haptic vocabulary, a keycap a word: a tap says its word alone, the key's own press muted. */
@Composable
private fun HapticsShelf() {
    val haptics = LocalHaptics.current
    val muted = remember(haptics) { Grammar({ _, _ -> }, haptics::now) { _, _ -> } }
    Shelf(R.string.specimen_haptics, null, shown = false) {
        Name(R.string.specimen_haptics_note)
        for (row in words.chunked(words.size / 2)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.CapStyle.gap)) {
            CompositionLocalProvider(LocalHaptics provides muted) {
                for ((word, name) in row) Button(stringResource(name), Modifier.weight(1f), kind = ButtonKind.NEUTRAL, size = ButtonSize.SMALL) { haptics.play(word) }
            }
        }
    }
}

/** How long the springs' plots run, past SETTLE's and TRAVEL's settling, and the step their curves are sampled at, in ms. */
private const val SPRING_SPAN = 800L
private const val SAMPLE = 4L

/** Where a share lies across a plot `tall` high: 0 near its foot, 1 near its head, room above for an overshoot. */
private fun rise(v: Float, tall: Float, pad: Float): Float {
    val (low, high) = -0.05f to 1.2f
    return pad + (tall - 2 * pad) * (1f - (v - low) / (high - low))
}

/** A spring's answer from 0 to 1 over the first 800 ms, the start and end levels, a tick each 100 ms, one where it settles. */
@Composable
private fun SpringPlot(named: Motion.Named) {
    Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(DS.Touch.target * 3)) {
            Label(named.name, role = TextRole.CAPTION, tone = Tone.INK2)
            val spring = stringResource(R.string.specimen_spring, decimal(named.damping.toDouble(), 2), decimal(named.stiffness.toDouble(), 0))
            Label(spring, role = TextRole.CAPTION, tone = Tone.INK2)
            Label(stringResource(R.string.specimen_ms, decimal(named.ms.toDouble(), 0)), role = TextRole.CAPTION, tone = Tone.INK2)
        }
        Canvas(Modifier.weight(1f).height(DS.Touch.target + DS.Space.m)) {
            val line = DS.Stroke.hairline.toPx()
            val pad = DS.Space.xs.toPx()
            val x = { t: Long -> size.width * t / SPRING_SPAN }
            for (level in listOf(0f, 1f)) {
                val y = rise(level, size.height, pad)
                drawLine(DS.Colour.hairline, Offset(0f, y), Offset(size.width, y), line)
            }
            val foot = rise(0f, size.height, pad)
            for (t in 100L until SPRING_SPAN step 100L) {
                drawLine(DS.Colour.hairline, Offset(x(t), foot), Offset(x(t), foot - DS.Space.xs.toPx()), line)
            }
            if (named.ms <= SPRING_SPAN) {
                drawLine(DS.Colour.ink2, Offset(x(named.ms.toLong()), foot), Offset(x(named.ms.toLong()), rise(1f, size.height, pad)), line)
            }
            val curve = Path()
            for (t in 0L..SPRING_SPAN step SAMPLE) {
                val y = rise(named.at(t), size.height, pad)
                if (t == 0L) curve.moveTo(x(t), y) else curve.lineTo(x(t), y)
            }
            drawPath(curve, DS.Colour.ink, style = Stroke(DS.Stroke.emphasis.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** A count among many, the frame unreadable, and a roll of one photo, its keys gone but their room kept. */
@Composable
private fun FrameCounters() {
    Shelf(R.string.specimen_counter, null, shown = false) {
        Counter(7, 23, stringResource(R.string.window_check), {})
        Counter(12, 36, stringResource(R.string.unreadable_frame), {})
        Counter(1, 1, stringResource(R.string.window_check), {})
    }
}

/** The window step's pieces alone, for their own picture: its counter. */
@Composable
fun WindowSpecimen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(DS.Touch.edge), verticalArrangement = Arrangement.spacedBy(DS.Space.l)) {
        FrameCounters()
    }
}


/** The type roles in the order of their size, each with its name and size, and the sample it is shown in. */
private val roles = listOf(
    TextRole.CAPTION to R.string.specimen_caption, TextRole.BODY to R.string.specimen_body, TextRole.LABEL to R.string.specimen_key,
    TextRole.TITLE to R.string.specimen_heading, TextRole.HEADLINE to R.string.specimen_z_screen, TextRole.MARK to R.string.specimen_mark,
)

/** Every role named and sized beside a sample set in it, the masthead, then figures stacked on one right edge. */
@Composable
private fun TypeShelf() {
    Shelf(R.string.specimen_type, null, shown = false) {
        for ((role, name) in roles) Row(verticalAlignment = Alignment.CenterVertically) {
            val t = token(role)
            val sized = stringResource(R.string.specimen_role, stringResource(name), t.fontSize.value.roundToInt(), t.lineHeight.value.roundToInt())
            Name(sized, Modifier.width(DS.Touch.target * 2 + DS.Space.l + DS.Space.s))
            val sample = if (role == TextRole.MARK) R.string.specimen_mark_sample else R.string.specimen_type_sample
            Label(stringResource(sample), Modifier.weight(1f), role = role)
        }
        Masthead(stringResource(R.string.tagline), compact = true)
    }
}

/** A readout as the engine sets it: its unit spaced as the language spaces it, `widest` the box it is given. */
@Composable
fun readout(value: String, unit: String = "", widest: String = value, atRest: Boolean = false, lean: String? = null): Readout {
    // English holds its percent to the figure, French spaces it, as the engine does.
    val french = LocalConfiguration.current.locales[0].language == "fr"
    return Readout(lean, value, unit, unit.isNotEmpty() && (unit != PERCENT || french), widest, atRest)
}

internal const val EV = "EV"
internal const val PERCENT = "%"

/** The readouts of a carousel's column, every sign and width at and off their rest: their right edges stand in a line. */
@Composable
fun figureColumn(): List<Readout> = listOf(
    readout("\u221236", PERCENT, "\u2212100"),
    readout("\u22129", PERCENT, "\u2212100"),
    readout("0", PERCENT, "\u2212100", atRest = true),
    readout(stringResource(R.string.specimen_figure_plus), EV, stringResource(R.string.specimen_widest)),
    readout("+12", PERCENT, "\u2212100"),
    readout("100", PERCENT, "100"),
)

@Composable
fun FigureColumn(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        for (r in figureColumn()) Figure(r)
    }
}

/** A run as a bar as long as it lasts on a scale of `span` ms, filled under its easing, its line along the top. */
@Composable
private fun RunBar(named: Motion.Named, span: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
        Label(
            stringResource(R.string.specimen_run, named.name, decimal(named.ms.toDouble(), 0)),
            Modifier.width(DS.Touch.target * 3),
            role = TextRole.CAPTION,
            tone = Tone.INK2,
        )
        Canvas(Modifier.weight(1f).height(DS.Space.l)) {
            val line = DS.Stroke.hairline.toPx()
            drawLine(DS.Colour.hairline, Offset(0f, size.height - line / 2), Offset(size.width, size.height - line / 2), line)
            val long = size.width * named.ms / span
            val top = Path()
            val under = Path().apply { moveTo(0f, size.height) }
            for (t in 0L..named.ms.toLong() step SAMPLE) {
                val at = Offset(long * t / named.ms, size.height * (1f - named.at(t)))
                if (t == 0L) top.moveTo(at.x, at.y) else top.lineTo(at.x, at.y)
                under.lineTo(at.x, at.y)
            }
            under.lineTo(long, 0f)
            under.lineTo(long, size.height)
            under.close()
            drawPath(under, DS.Colour.chosen)
            top.lineTo(long, 0f)
            drawPath(top, DS.Colour.ink, style = Stroke(DS.Stroke.emphasis.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** The motion verbs' named springs and runs, each drawn from its own spec, so a curve can be held to its table. */
@Composable
private fun MotionShelf() {
    Shelf(R.string.specimen_motion, null, shown = false) {
        Name(R.string.specimen_springs)
        for (spring in Motion.springs) SpringPlot(spring)
        val span = Motion.runs.maxOf { it.ms }
        Name(R.string.specimen_runs)
        for (run in Motion.runs) RunBar(run, span)
    }
}

/** Every shelf, in the order direction §2 and §4 name them. */
private val shelves: List<@Composable () -> Unit> = listOf(
    { InkShelf() }, { TypeShelf() }, { CommitShelf() }, { GlyphShelf() }, { SegmentedShelf() }, { RowShelf() }, { DisclosureShelf() },
    { ProgressV3Shelf() }, { Sliders() }, { Switches() }, { StripShelf() }, { RollObjectShelf() }, { TagShelf() }, { MenuCardShelf() }, { PopoverShelf() }, { BlobShelf() },
    { SnackbarShelf() }, { FaultShelf() }, { HapticsShelf() }, { MotionShelf() },
    // The parts the screens still lay, until their screens move onto the components above.
    { Keys() }, { BarShelf() }, { ValueRows() }, { Hollows() }, { FilmShelf() }, { Veils() }, { Readouts() }, { StepHeaders() },
    { SheetShelf() }, { DialRows() }, { DialogShelf() }, { NoticeShelf() }, { Chips() }, { ChoiceRows() }, { OptionRails() },
    { Counters() }, { MenuShelf() }, { Groups() }, { TextFields() }, { ProgressShelf() }, { Blocks() }, { Sheets() },
    { Marks() }, { Lessons() }, { Panes() }, { DockShelf() }, { Prints() }, { Slips() }, { AccessShelf() },
)

/** The motion shelf alone, as the specimen lays it, for a close look at its curves. */
@Composable
fun MotionSpecimen(modifier: Modifier = Modifier) {
    // On its side the shelf keeps one of the specimen's two columns, so its plots read at the specimen's scale.
    BoxWithConstraints(modifier.fillMaxWidth().padding(DS.Touch.edge)) {
        val column = if (maxWidth > DS.Touch.target * 12) (maxWidth - DS.Space.l * 2) / 2 else maxWidth
        Box(Modifier.widthIn(max = column)) { MotionShelf() }
    }
}

/**
 * The design system's specimen: every component in every state under the one light, its material named, as long as
 * its shelves; on a wide screen in two columns cut where their feet come nearest.
 */
@Composable
fun Specimen(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(DS.Touch.edge)) {
        val gap = DS.Space.l
        if (maxWidth > DS.Touch.target * 12) {
            Balanced(gap, gap * 2)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) { for (shelf in shelves) shelf() }
        }
    }
}

/** The shelves in two columns `between` apart, each kept whole and in order, split where the two heights differ least. */
@Composable
private fun Balanced(gap: androidx.compose.ui.unit.Dp, between: androidx.compose.ui.unit.Dp) {
    Layout({ for (shelf in shelves) shelf() }) { measurables, constraints ->
        val space = gap.roundToPx()
        val width = (constraints.maxWidth - between.roundToPx()) / 2
        val placed = measurables.map { it.measure(Constraints.fixedWidth(width)) }
        val tall = { from: Int, to: Int -> (from until to).sumOf { placed[it].height } + space * maxOf(0, to - from - 1) }
        val cut = (1 until placed.size).minBy { k -> maxOf(tall(0, k), tall(k, placed.size)) }
        layout(constraints.maxWidth, maxOf(tall(0, cut), tall(cut, placed.size))) {
            var y = 0
            placed.forEachIndexed { i, p ->
                if (i == cut) y = 0
                p.placeRelative(if (i < cut) 0 else width + between.roundToPx(), y)
                y += p.height + space
            }
        }
    }
}

@Preview(widthDp = 412, heightDp = 3000, backgroundColor = 0xFF0D0D0D, showBackground = true)
@Composable
private fun SpecimenPreview() {
    ProvideHaptics { Surface(ground = Ground.GROUND, alignment = Alignment.TopCenter) { Specimen() } }
}
