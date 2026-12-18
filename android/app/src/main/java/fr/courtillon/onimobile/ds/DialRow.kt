package fr.courtillon.onimobile.ds

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.provider.Settings
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * How far a text whose baseline lies at `baseline` in a row `rowHeight` tall moves so its x-height midline, `xHeight`
 * above its baseline halved, stands `lift` above the row's middle: the eye's centre, not the line box's.
 */
fun opticalShift(rowHeight: Float, baseline: Float, xHeight: Float, lift: Float): Float =
    rowHeight / 2 - lift + xHeight / 2 - baseline

/** The points a row's label and value lean and shrink about: each on its own outer edge, so both edges stay straight. */
fun spine(direction: LayoutDirection): Pair<TransformOrigin, TransformOrigin> =
    if (direction == LayoutDirection.Ltr) TransformOrigin(0f, 0.5f) to TransformOrigin(1f, 0.5f)
    else TransformOrigin(1f, 0.5f) to TransformOrigin(0f, 0.5f)

/** Whether the phone asks for no motion, its animations off: flourishes are then left out, never what they say. */
@Composable
fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}

/** A carousel row's two faces: outside the lens and lit inside it, each label and value with its ink. */
class DialFaces(val label: TextStyle, val value: TextStyle, val litLabel: TextStyle, val litValue: TextStyle, val xHeight: Float)

/**
 * The faces of a row `idle` or not, `departed` from its rest or not: outside the lens a regular label in secondary
 * ink, inside it semibold in primary; the value in primary when changed on this frame, tertiary at rest.
 */
@Composable
fun dialFaces(idle: Boolean, departed: Boolean): DialFaces {
    val st = DS.DialStyle
    val value = if (departed) Tone.PRIMARY else Tone.TERTIARY
    val label = textStyle(TextRole.LABEL, if (idle) Tone.TERTIARY else Tone.SECONDARY)
    val litLabel = textStyle(TextRole.LABEL, if (idle) Tone.TERTIARY else Tone.PRIMARY).copy(fontWeight = DS.Type.strong)
    val plain = textStyle(TextRole.VALUE, value)
    val lit = plain.copy(fontWeight = DS.Type.strong, fontSize = (plain.fontSize.value + st.litBoost.value).sp)
    return DialFaces(label, plain, litLabel, lit, xHeight(litLabel))
}

/** The x-height of `style`'s face at its size, in pixels, measured once a density and face. */
@Composable
fun xHeight(style: TextStyle): Float {
    val face = LocalFontFamilyResolver.current.resolve(style.fontFamily, style.fontWeight ?: FontWeight.Normal).value as? Typeface
    val density = LocalDensity.current
    return remember(face, density, style.fontSize) {
        val paint = Paint().apply {
            typeface = face
            textSize = with(density) { style.fontSize.toPx() }
        }
        val bounds = Rect()
        paint.getTextBounds("x", 0, 1, bounds)
        bounds.height().toFloat()
    }
}

/**
 * One row of the carousel, `lit` the copy inside the lens: its label and value on two straight verticals `textInset`
 * in from the lens's ends, each leaning and shrinking about its own edge by `off`, the row's distance from the lens in
 * rows. A row `departed` from its rest wears a dot left of its label; its slot is kept, so the spine never moves.
 */
@Composable
fun DialRow(label: String, value: String, faces: DialFaces, lit: Boolean, departed: Boolean, off: () -> Float, modifier: Modifier = Modifier) {
    val st = DS.DialStyle
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val (labelOrigin, valueOrigin) = spine(LocalLayoutDirection.current)
    val density = LocalDensity.current
    val (rowHeight, lift, dot, gap) = with(density) { listOf(st.item.toPx(), st.lift.toPx(), st.dot.toPx(), st.dotGap.toPx()) }
    val lean = { origin: TransformOrigin ->
        Modifier.graphicsLayer {
            val o = off()
            val shrink = max(st.shrinkFloor, 1f - abs(o) * st.shrink)
            scaleX = shrink
            scaleY = shrink
            rotationX = (-o * st.tilt).coerceIn(-st.tiltMax, st.tiltMax)
            cameraDistance = st.camera * density.density
            transformOrigin = origin
        }
    }
    // Each text laid by its baseline, so the label and the value share one and the x-height sits on the optical centre.
    val seat = Modifier.layout { measurable, constraints ->
        val p = measurable.measure(constraints.copy(minHeight = 0))
        val shift = opticalShift(rowHeight, p[FirstBaseline].toFloat(), faces.xHeight, lift).roundToInt()
        layout(p.width, rowHeight.roundToInt()) { p.place(0, shift) }
    }
    Row(modifier.fillMaxWidth().height(st.item).padding(horizontal = st.textInset)) {
        BasicText(
            label,
            Modifier
                .weight(1f)
                .then(lean(labelOrigin))
                .drawBehind {
                    if (departed) {
                        val x = if (rtl) size.width + gap + dot / 2 else -gap - dot / 2
                        drawCircle(DS.Ink.primary, dot / 2, Offset(x, rowHeight / 2 - lift))
                    }
                }
                .then(seat),
            style = if (lit) faces.litLabel else faces.label,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(st.labelGap))
        BasicText(value, lean(valueOrigin).then(seat), style = if (lit) faces.litValue else faces.value, maxLines = 1, softWrap = false)
    }
}
