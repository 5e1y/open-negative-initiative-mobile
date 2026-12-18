package fr.courtillon.onimobile.ds

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.R
import kotlin.math.roundToInt

/**
 * `ds::progress` with its line (direction §4.7): "verb · n sur N" Body Medium `ink` at the left, the time Body `ink2`
 * at the right, 8 above the bar; `fraction` null for work with no count. When both do not fit on one line, as at a
 * large font, the time goes under the words and neither is cut.
 */
@Composable
fun ProgressLine(words: String, fraction: Float?, modifier: Modifier = Modifier, time: String? = null) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DS.ProgressStyle.lineGap)) {
        Layout({
            Label(words, emphasis = true, wrap = true, figures = true)
            if (time != null) Label(time, tone = Tone.INK2, wrap = true, figures = true)
            // The words told politely as they change; the bar's fill is never read out.
        }, Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) { parts, c ->
            val gap = DS.Space.s.roundToPx()
            val loose = c.copy(minWidth = 0, minHeight = 0)
            val said = parts.getOrNull(1)
            val beside = said != null && parts[0].maxIntrinsicWidth(c.maxHeight) + gap + said.maxIntrinsicWidth(c.maxHeight) <= c.maxWidth
            val first = parts[0].measure(loose)
            val second = said?.measure(loose)
            val tall = if (second == null) first.height else if (beside) maxOf(first.height, second.height) else first.height + second.height
            layout(c.maxWidth, tall) {
                first.placeRelative(0, 0)
                if (second != null) {
                    if (beside) second.placeRelative(c.maxWidth - second.width, 0) else second.placeRelative(0, first.height)
                }
            }
        }
        Progress(fraction)
    }
}

/**
 * The entry sheet's row (direction §4.9 c): a − key, the value as typed, a + key, each key one engine step; the sheet
 * round it names the parameter and holds "Appliquer" at its foot.
 */
@Composable
fun EntryRow(value: String, edited: (String) -> Unit, less: () -> Unit, more: () -> Unit, modifier: Modifier = Modifier, applied: () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button("", icon = Icons.minus, help = stringResource(R.string.entry_less), size = ButtonSize.SMALL, clicked = less)
        // Figures only, and the keyboard's Done applies the value as the foot key does.
        TextField(
            value, "", Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { applied() }),
            edited = edited,
        )
        Button("", icon = Icons.plus, help = stringResource(R.string.entry_more), size = ButtonSize.SMALL, clicked = more)
    }
}

/** The entry sheet: `name` as its title, the `EntryRow`, "Appliquer" pinned at its foot. */
@Composable
fun EntrySheet(
    name: String,
    value: String,
    edited: (String) -> Unit,
    less: () -> Unit,
    more: () -> Unit,
    applied: () -> Unit,
    closed: () -> Unit,
    modifier: Modifier = Modifier,
    kind: SheetKind = SheetKind.FLOATING,
) {
    Sheet(
        name,
        modifier,
        kind = kind,
        closed = closed,
        pinned = true,
        foot = { Button(stringResource(R.string.entry_apply), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT, clicked = applied) },
    ) { EntryRow(value, edited, less, more, applied = applied) }
}

/**
 * The roll object (direction §4.11): a sleeve, `prints` fanned out of its top (none: blank cards), its front `frost`
 * under white 8 %; under it the `name` and a pill. `missing` dims it with `why`; `foot` lies along its foot. `blank`
 * holds no roll at all: two plain cards, no negative.
 */
@Composable
fun RollObject(
    name: String,
    count: Int,
    prints: List<ImageBitmap>?,
    modifier: Modifier = Modifier,
    missing: Boolean = false,
    why: String? = null,
    glyph: ImageVector? = null,
    pill: String? = null,
    frost: ImageBitmap? = null,
    lead: Modifier = Modifier,
    labelled: Boolean = true,
    blank: Boolean = false,
    foot: @Composable BoxScope.() -> Unit = {},
) {
    val s = DS.RollObjectStyle
    val said = pill ?: if (prints == null) stringResource(R.string.roll_prepare) else pluralStringResource(R.plurals.photos, count, count)
    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = "$name, $said" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(s.gap),
    ) {
        // Out of reach, the sleeve dims; its words stay whole, so the reason reads.
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).alpha(if (missing) s.missing else 1f)) {
            val side = maxWidth
            val shape = RoundedCornerShape(s.radius)
            Box(Modifier.fillMaxSize()) {
                // The back, lower than the prints, so they rise out of the sleeve's top.
                Box(Modifier.fillMaxSize().padding(top = side * s.back).clip(shape).background(s.body))
                Fan(prints, side, lead, blank)
                // The front face: the lead print blurred through white 8 %, its top edge lit.
                Box(
                    Modifier.fillMaxWidth().height(side * (1f - s.front)).align(Alignment.BottomCenter).clip(shape)
                        .background(s.body)
                        .drawWithCache {
                            val whole = IntSize(size.width.roundToInt(), size.height.roundToInt())
                            onDrawBehind {
                                if (frost != null) drawImage(frost, dstSize = whole, alpha = s.frostAlpha)
                                else if (prints == null && !blank) drawRect(s.mask, alpha = s.maskThrough)
                                // Glassine: a soft sheen lit at the top, fading down the face.
                                drawRect(Brush.verticalGradient(listOf(s.sheenTop, s.sheenFoot)))
                                drawRect(s.frontFill)
                                drawLine(DS.Colour.lit, Offset(0f, 0f), Offset(size.width, 0f), DS.Stroke.hairline.toPx())
                            }
                        },
                )
                foot()
            }
        }
        if (labelled) {
            Label(name, tone = if (missing) Tone.INK2 else Tone.INK, emphasis = true, centred = true, wrap = true, lines = s.nameLines)
            CountPill(said)
        }
        if (missing && why != null) Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs), verticalAlignment = Alignment.CenterVertically) {
            if (glyph != null) Icon(glyph, Modifier.size(s.glyph), DS.Colour.ink)
            Label(why, role = TextRole.CAPTION, centred = true, wrap = true)
        }
    }
}

/** A strip of uncut negative in the orange mask: one denser frame, its holes along both edges, its edge print. */
private fun DrawScope.negative() {
    val s = DS.RollObjectStyle
    val w = size.width
    val h = size.height
    drawRect(s.mask)
    drawRoundRect(s.maskFrame, Offset(w * 0.08f, h * 0.26f), Size(w * 0.84f, h * 0.48f), CornerRadius(h * 0.04f))
    val hole = Size(w / 16f, h * 0.08f)
    for (i in 0 until 7) {
        val x = w * (i + 0.5f) / 7f - hole.width / 2
        drawRoundRect(s.maskHole, Offset(x, h * 0.07f), hole, CornerRadius(hole.height / 3))
        drawRoundRect(s.maskHole, Offset(x, h * 0.85f), hole, CornerRadius(hole.height / 3))
    }
    // The edge print: short marks between the frame and the holes, as a maker's numbers read from afar.
    val y = h * 0.2f
    listOf(0.12f to 0.2f, 0.24f to 0.27f, 0.31f to 0.42f, 0.62f to 0.66f, 0.7f to 0.8f).forEach { (a, b) ->
        drawLine(s.maskInk, Offset(w * a, y), Offset(w * b, y), h * 0.035f)
    }
}

/** Up to three prints fanned from the sleeve's top, the first in the middle and over the others; blank cards for none. */
@Composable
private fun Fan(prints: List<ImageBitmap>?, side: Dp, lead: Modifier, blank: Boolean) {
    val s = DS.RollObjectStyle
    val wide = side * s.printWide
    val tall = side * s.printTall
    val middle = (side - wide) / 2
    val spread = side * s.spread
    val shape = RoundedCornerShape(s.printRadius)
    // Drawn left, right, then the middle over both; a roll not prepared shows two blank cards.
    val laid: List<Pair<Int, ImageBitmap?>> = when {
        prints == null || prints.isEmpty() -> listOf(0 to null, 2 to null)
        prints.size == 1 -> listOf(1 to prints[0])
        prints.size == 2 -> listOf(0 to prints[1], 1 to prints[0])
        else -> listOf(0 to prints[1], 2 to prints[2], 1 to prints[0])
    }
    laid.forEach { (place, print) ->
        val x = middle + spread * (place - 1)
        Box(
            Modifier
                .offset(x = x, y = side * s.printTop + if (place == 1) 0.dp else s.printDrop)
                .width(wide)
                .height(tall)
                .rotate(s.fan[place])
                .shadow(s.printBlur, shape, ambientColor = s.printShadow, spotColor = s.printShadow)
                .clip(shape)
                .then(if (print != null) Modifier.background(s.printEdge) else if (blank) Modifier.background(s.blank) else Modifier.drawBehind { negative() }),
        ) {
            if (print != null) Image(
                print,
                null,
                (if (place == 1) lead else Modifier).fillMaxSize().padding(s.printBorder).clip(RoundedCornerShape(s.printRadius - s.printBorder)),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
