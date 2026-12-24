package fr.courtillon.onimobile.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Blob
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.FigureRole
import fr.courtillon.onimobile.ds.StepHand
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.ui.painted
import uniffi.oni_mobile_ffi.Ink
import uniffi.oni_mobile_ffi.Lit

/** A slider no hand holds. */
internal object Still : SliderHand {
    override fun grab() {}
    override fun slide(position: Float) {}
    override fun release() {}
    override fun reset() {}
}

/** − and + no hand presses. */
private object Unstepped : StepHand {
    override fun tapped() {}
    override fun held() {}
    override fun repeated() {}
    override fun lifted() {}
}

/** The five inks, as their tokens name them, on whatever surface holds them. */
@Composable
private fun Inks() {
    val inks = listOf(
        "primary" to DS.Colour.ink,
        "secondary" to DS.Colour.ink2,
        "tertiary" to DS.Colour.ink2,
        "disabled" to DS.Colour.inkOff,
        "full" to DS.Colour.ink,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        for ((name, ink) in inks) BasicText(name, style = textStyle(TextRole.CAPTION).copy(color = ink))
    }
}

/** A surface of the stack, `fill`, its inks and what it holds one step up. */
@Composable
private fun Layer(fill: Color, inner: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().background(fill, RoundedCornerShape(DS.Corner.card)).padding(DS.Space.m),
        verticalArrangement = Arrangement.spacedBy(DS.Space.m),
    ) {
        Inks()
        inner()
    }
}

/** The ramps' pairs as the engine lights a track, each named by its two hues. */
private val pairs = listOf(
    "blue · yellow" to Lit.Bipolar(Ink.BLUE, Ink.YELLOW),
    "green · magenta" to Lit.Bipolar(Ink.GREEN, Ink.MAGENTA),
    "red · cyan" to Lit.Bipolar(Ink.RED, Ink.CYAN),
)

/**
 * The design system's colours side by side: the stack from the hollow up, each a step from its parent with the inks on
 * it; every ramp pair at rest and under the hand; the export key at rest, the one accent, and sunk beside a neutral cap.
 */
@Composable
fun Colours() {
    val stack = @Composable {
        Column(verticalArrangement = Arrangement.spacedBy(DS.Space.m)) {
            Inks()
            Layer(DS.Colour.hollow)
            Layer(DS.Colour.surface) { Layer(DS.Colour.control) }
        }
    }
    // A pair at rest, or turned toward its low end.
    val track = @Composable { pair: Pair<String, Lit>, turned: Boolean ->
        val (name, lit) = pair
        val value = if (turned) figure("−0.48") else figure("0.00", atRest = true)
        Blob(
            name, value.value, if (turned) 0.38f else 0.5f, Still, Unstepped, Unstepped, "", "", Icons.minus, Icons.plus,
            stepping = true, fill = painted(lit), rest = 0.5f,
        ) { Figure(value, role = FigureRole.BODY, centred = true) }
    }
    val tracks = @Composable { turned: Boolean ->
        Column(verticalArrangement = Arrangement.spacedBy(DS.Space.s)) { for (pair in pairs) track(pair, turned) }
    }
    val keys = @Composable {
        val word = stringResource(R.string.export)
        Row(horizontalArrangement = Arrangement.spacedBy(DS.CapStyle.gap)) {
            Button(stringResource(R.string.close), kind = ButtonKind.NEUTRAL) {}
            Button(word, icon = Icons.share, size = ButtonSize.SMALL, kind = ButtonKind.ACCENT) {}
            Button(word, icon = Icons.share, size = ButtonSize.SMALL, kind = ButtonKind.ACCENT, sunk = true) {}
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(DS.Touch.edge)) {
        // On its side the tracks take two columns, at rest and turned, so all six fit the height.
        if (maxWidth > maxHeight) Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.l)) {
            Column(Modifier.weight(2f), verticalArrangement = Arrangement.spacedBy(DS.Space.l)) {
                stack()
                keys()
            }
            Column(Modifier.weight(1f)) { tracks(false) }
            Column(Modifier.weight(1f)) { tracks(true) }
        } else Column(verticalArrangement = Arrangement.spacedBy(DS.Space.l)) {
            stack()
            Column(verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                for (pair in pairs) {
                    track(pair, false)
                    track(pair, true)
                }
            }
            keys()
        }
    }
}

/** Whether `argb`, a pixel of a shot, is the ground's grey. */
fun isGround(argb: Int) = argb and 0xFFFFFF == DS.Colour.ground.toArgb() and 0xFFFFFF

/** The longest run of rows off the ground down column `x` of `image`: a picture laid on the stage. */
fun pictureRows(image: java.awt.image.BufferedImage, x: Int): IntRange {
    var best = IntRange.EMPTY
    var start = -1
    for (y in 0..image.height) {
        val off = y < image.height && !isGround(image.getRGB(x, y))
        if (off && start < 0) start = y
        if (!off && start >= 0) {
            if (y - start > best.count()) best = start until y
            start = -1
        }
    }
    return best
}
