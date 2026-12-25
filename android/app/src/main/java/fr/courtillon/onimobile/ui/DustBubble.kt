package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.roll.Caught
import fr.courtillon.onimobile.roll.Followed
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/** Where the dust's parts lie in the window: the stage, whose photo the finger is on, and the case a bubble flies to. */
@Stable
internal class DustPlaces {
    var stage by mutableStateOf(Rect.Zero)
    var berth by mutableStateOf<Rect?>(null)
}

/**
 * The bubble over the editor, for what a finger hides: the stroke it traces, seen larger; then the defect it took, seen
 * standing, gone, and carried off to its case in the row. `image` is the photo's rect in the stage.
 */
@Composable
internal fun DustBubble(m: RollModel, places: DustPlaces, image: () -> Rect?) {
    val d = m.dusting
    var at by remember { mutableStateOf(Offset.Zero) }
    Spacer(Modifier.fillMaxSize().onGloballyPositioned { at = it.positionInWindow() })
    val here = { places.stage.translate(-at) }
    Following(m, here, image)
    d.caught?.let { c -> Carried(m, c, here, { places.berth?.translate(-at) }, image) }
}

/** The disc over a stroke under the finger, the photo in it with what is traced, once the engine has shown some of it. */
@Composable
private fun Following(m: RollModel, stage: () -> Rect, image: () -> Rect?) {
    val d = m.dusting
    val f = d.followed?.takeIf { it.picture != null }
    val lit = fade(f != null)
    val last = remember { arrayOfNulls<Followed>(1) }
    if (f != null) last[0] = f
    val path = remember { Path() }
    Spacer(Modifier.fillMaxSize().drawBehind {
        val now = last[0]?.takeIf { lit.value > 0f } ?: return@drawBehind
        val picture = now.picture ?: return@drawBehind
        val photo = image() ?: return@drawBehind
        val c = over(stage().topLeft + now.finger, stage())
        val k = DS.DustStyle.magnify.toFloat()
        val off = { p: Offset -> Offset((p.x - now.at.x) * photo.width, (p.y - now.at.y) * photo.height) * k }
        disc(c, lit.value) {
            seen(picture, c + off(now.seen), size = Size(picture.width.toFloat(), picture.height.toFloat()), alpha = 1f)
            d.laid.lastOrNull()?.takeIf { !it.done }?.let { h -> traced(h.points.map { c + off(it) }, h.brush * photo.width * k, path, 1f) }
        }
    })
}

/** The defect `c` in the disc: there, then gone as the photo is healed, then the disc off to its case, `berth`. */
@Composable
private fun Carried(m: RollModel, c: Caught, stage: () -> Rect, berth: () -> Rect?, image: () -> Rect?) {
    val st = DS.DustStyle
    val reduced = reducedMotion()
    val come = remember(c) { motionShare(0f) }
    val clean = remember(c) { motionShare(0f) }
    val fly = remember(c) { motionShare(0f) }
    LaunchedEffect(c) {
        come.easeTo(1f, DS.LoupeStyle.inMs, reduced)
        delay(st.standsMs)
        snapshotFlow { c.healed }.first { it }
        clean.easeTo(1f, st.goesMs, reduced)
        delay(st.cleanlyMs)
        fly.easeTo(1f, st.flyMs, reduced, Curve.STANDARD)
        m.dusting.landed(c)
    }
    Spacer(Modifier.fillMaxSize().drawBehind {
        val photo = image() ?: return@drawBehind
        val s = stage()
        val from = over(s.topLeft + photo.topLeft + Offset(c.from.x * photo.width, c.from.y * photo.height), s)
        val to = berth()?.center ?: from
        val t = fly.value
        val at = if (reduced) from else lerp(from, to, t)
        val k = if (reduced) 1f else (DS.LoupeStyle.startScale + (1f - DS.LoupeStyle.startScale) * come.value) * (1f + (st.flyTo - 1f) * t)
        val side = Size(st.bubble.toPx(), st.bubble.toPx())
        scale(k, at) {
            disc(at, come.value * (1f - ((t - LANDS) / (1f - LANDS)).coerceIn(0f, 1f))) {
                seen(c.before.picture, at, side, 1f)
                c.after?.let { seen(it, at, side, clean.value) }
            }
        }
    })
}

/** Where the bubble stands for a finger at `finger`: lifted off it, inside `stage`. */
private fun DrawScope.over(finger: Offset, stage: Rect): Offset = loupeCentre(finger, stage, this, DS.DustStyle.bubble, DS.DustStyle.bubbleLift)

/** A disc of the ground at `c` holding what is drawn in it by `within`, cut to its round, and its rim. */
private fun DrawScope.disc(c: Offset, alpha: Float, within: DrawScope.() -> Unit) {
    if (alpha <= 0f) return
    val st = DS.DustStyle
    val r = st.bubble.toPx() / 2
    val room = Rect(c, r + st.rim.toPx() * 2)
    drawContext.canvas.saveLayer(room, Paint().apply { this.alpha = alpha })
    drawContext.canvas.saveLayer(room, Paint())
    within()
    drawContext.canvas.saveLayer(room, Paint().apply { blendMode = BlendMode.DstIn })
    drawCircle(DS.Colour.ground, r, c)
    drawContext.canvas.restore()
    drawContext.canvas.restore()
    drawCircle(st.rimInk, r, c, style = Stroke((st.stroke + st.rim * 2).toPx()))
    drawCircle(st.bubbleRim, r, c, style = Stroke(st.stroke.toPx()))
    drawContext.canvas.restore()
}

/** `picture` centred on `c`, `size` large. */
private fun DrawScope.seen(picture: ImageBitmap, c: Offset, size: Size, alpha: Float) = drawImage(
    picture,
    dstOffset = IntOffset((c.x - size.width / 2).roundToInt(), (c.y - size.height / 2).roundToInt()),
    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
    alpha = alpha,
)

/** The bubble fades into its case over what is left of its way from this share of it. */
private const val LANDS = 0.8f
