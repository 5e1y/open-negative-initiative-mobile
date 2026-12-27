package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Blob
import fr.courtillon.onimobile.ds.CropStyle
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.FigureRole
import fr.courtillon.onimobile.ds.FormatFace
import fr.courtillon.onimobile.ds.Formats
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.ResetKey
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.StepHand
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.settleSize
import fr.courtillon.onimobile.roll.Cropping
import fr.courtillon.onimobile.roll.RollModel
import uniffi.oni_mobile_ffi.CropFormat
import uniffi.oni_mobile_ffi.Readout
import java.util.Locale
import kotlin.math.abs

/** The crop's formats over the angle, a free frame first; the photo whole again comes before them once anything is changed. */
@Composable
internal fun CropFormats(m: RollModel, modifier: Modifier = Modifier) {
    val c = m.cropping
    val formats = c.opened?.formats.orEmpty()
    val free = stringResource(R.string.crop_free)
    val original = stringResource(R.string.crop_original)
    val faces = remember(formats, c.format, c.upright, free, original) { listOf(FormatFace(free, null)) + formats.map { face(it, original, it == c.format && c.upright) } }
    Row(modifier.semantics { isTraversalGroup = true }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.settleSize()) { ResetKey(c.changed && c.up, stringResource(R.string.crop_reset), Modifier.padding(start = CropStyle.resetSide)) { c.reset() } }
        Formats(faces, formats.indexOf(c.format) + 1, Modifier.weight(1f, fill = false), enabled = c.up && formats.isNotEmpty()) { i -> c.choose(formats.getOrNull(i - 1)) }
    }
}

/** A format's name and shape, the held one the way its frame stands. */
private fun face(f: CropFormat, original: String, upright: Boolean): FormatFace {
    val (long, short) = f.long to f.short
    val ratio = long.toFloat() / short.toFloat()
    val name = if (f.key == ORIGINAL) original else f.key.split(':').let { sides -> if (upright) sides.reversed() else sides }.joinToString(":")
    return FormatFace(name, if (upright) 1 / ratio else ratio)
}

/** The engine's key for the photo's own shape, the one format with no figures to its name. */
private const val ORIGINAL = "original"

/** The photo's angle under its frame, on the editor's slider: a double tap has it straight. */
@Composable
internal fun CropBand(m: RollModel, arriving: Boolean, modifier: Modifier = Modifier) {
    val c = m.cropping
    val locale = LocalConfiguration.current.locales[0]
    val widest = c.opened?.widest?.toDouble() ?: return
    val readout = remember(c.angle, widest, locale) { degrees(c.angle, widest, locale) }
    val straight = stringResource(R.string.effect_reset)
    Blob(
        stringResource(R.string.crop_angle),
        readout.value + readout.unit,
        (c.angle / widest / 2 + MIDDLE).toFloat(),
        object : SliderHand {
            override fun grab() { c.straightening = true }
            override fun slide(position: Float) = c.lean((position - MIDDLE) * 2 * widest)
            override fun release() { c.straightening = false }
            override fun reset() = c.straight()
        },
        less = nudge(c, -CropStyle.step),
        more = nudge(c, CropStyle.step),
        lessHelp = stringResource(R.string.effect_less),
        moreHelp = stringResource(R.string.effect_more),
        lessGlyph = Icons.minus,
        moreGlyph = Icons.plus,
        stepping = c.up,
        modifier = modifier.semantics { customActions = if (c.angle == 0.0) emptyList() else listOf(CustomAccessibilityAction(straight) { c.straight(); true }) },
        rest = MIDDLE.toFloat(),
        arriving = arriving && !reducedMotion(),
    ) { Figure(readout, Modifier.clearAndSetSemantics {}, role = FigureRole.BODY, centred = true) }
}

private fun nudge(c: Cropping, by: Double) = object : StepHand {
    private fun step() = c.lean(c.angle + by)
    override fun tapped() = step()
    override fun held() {
        c.straightening = true
        step()
    }
    override fun repeated() = step()
    override fun lifted() { c.straightening = false }
}

/** `angle` as the editor's figures read: its sign, a tenth, the language's own point. */
internal fun degrees(angle: Double, widest: Double, locale: Locale): Readout {
    val figure = { v: Double -> String.format(locale, "%.1f", v) }
    val sign = if (angle > 0) "+" else if (angle < 0) "\u2212" else ""
    return Readout(null, sign + figure(abs(angle)), "°", false, "\u2212" + figure(widest), angle == 0.0)
}

private const val MIDDLE = 0.5
