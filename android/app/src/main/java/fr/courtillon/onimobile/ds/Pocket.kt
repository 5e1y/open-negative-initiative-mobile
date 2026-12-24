package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** A roll's canister as a sticker cut out with a white edge, drawn once: `art` is where its canister lies in `image`. */
@Immutable
class PocketSticker(val image: ImageBitmap, val art: Rect, val colours: PocketColours)

/** One print's picture as it is drawn each frame: its shader, and the part of it the print shows. */
internal class Shown(image: ImageBitmap, aspect: Float) {
    val brush = ShaderBrush(ImageShader(image))
    val crop: Rect

    init {
        val (w, h) = image.width.toFloat() to image.height.toFloat()
        val size = if (w / h > aspect) Size(h * aspect, h) else Size(w, w / aspect)
        crop = Rect(Offset((w - size.width) / 2, (h - size.height) / 2), size)
    }
}

/**
 * A roll as its pocket (owner, 2026-12-22), the one drawing of it on every screen: `prints` fanned out of it, the first on
 * top at the right, its `name` and `count` pressed into its front beside its canister's `sticker`, cut, made and coloured
 * as its `look` says, in its `film`'s colours, its paper bare without one. Its sheets are images made once at the screen's own pixels, laid each frame in perspective in one
 * fixed order, so none crosses another. What moves is read as it is drawn, so none recomposes: `open` its fan's spread,
 * `shut` how far it is closed on its prints, its flap over them, `tilt` how the eye sees it, `sway`, `lift` (each print's)
 * and `seat` (the sticker's), `away` how many units short of its place a print is, straight along its own lean: one on its
 * way in or out, not drawn at `Float.POSITIVE_INFINITY`. With `key`, its first print is where that flight lands and leaves from, the front drawn
 * over it. A look changed dissolves over the one before; one that `waits` is made that many milliseconds later. `shelved`,
 * it is its spine alone until it is `near` enough to stand; `seen` through as much as it says. It speaks of nothing.
 */
@Composable
fun Pocket(
    prints: List<PilePrint>,
    name: String,
    count: String?,
    sticker: PocketSticker?,
    modifier: Modifier = Modifier,
    look: PocketLook = PocketLook.PLAIN,
    film: PocketColours? = sticker?.colours ?: PocketStyle.plain,
    key: String? = null,
    waits: Int = 0,
    open: () -> Float = { 1f },
    shut: () -> Float = { 0f },
    tilt: () -> Tilt = { Tilt() },
    sway: () -> Float = { 0f },
    lift: (Int) -> Float = { 0f },
    seat: () -> Float = { 1f },
    away: (Int) -> Float = { 0f },
    shelved: Boolean = false,
    near: Boolean = true,
    seen: () -> Float = { 1f },
) {
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(PocketStyle.wide / look.shape.tall)) {
        val wide = with(LocalDensity.current) { maxWidth.roundToPx() }
        // The one before is worn until the new one is made, so a look tried never blinks.
        val recipe = PocketRecipe(look, film, name, count, wide, LocalDensity.current.fontScale)
        val art = rememberPocketArt(recipe, waits, near, drafted = true)
        val spine = rememberPocketSpine(recipe, waits, shelved)
        val worn = remember { Worn(art) }
        LaunchedEffect(art) { if (art != null) worn.put(art, shelved) }
        val shown = prints.take(PocketStyle.prints)
        val pictures = remember(shown.map { (it as? PilePrint.Photo)?.image }) { pictured(shown) }
        val behind = remember(pictures) { windowed(prints) }
        val string = remember { PocketString() }
        val stood by rememberUpdatedState { it: PocketArt ->
            Stand(PocketLayout(wide.toFloat(), it.look.shape), it, open(), shut().coerceIn(0f, 1f), tilt(), shown.size, sticker, seat(), string)
        }
        fun stand() = worn.now?.let { stood(it) }
        val flight = LocalFlight.current
        val hooked = if (key == null || shown.isEmpty()) Modifier else Modifier.pocketFlight(flight, key, { stand()?.run { front() } }) {
            stand()?.landing() ?: PocketLayout(wide.toFloat(), look.shape).print(0, shown.size, open())
        }
        val come = fade(worn.now != null || spine != null)
        Spacer(
            // Seen through by hand: a layer would cut what stands out of its place, a spine under its foot.
            hooked.fillMaxSize().drawBehind { shownBy(come.value * seen()) {
                fun whole(s: Stand) = translate(0f, size.height - s.l.box.height) {
                    s.run { behind(behind) }
                    val lean = sway()
                    var raised = -1
                    for (k in shown.indices.reversed()) if (lift(k) > LIFTED && (raised < 0 || lift(k) > lift(raised))) raised = k
                    fun lay(k: Int) {
                        if (s.lying) return
                        val far = away(k)
                        if (far < Float.POSITIVE_INFINITY) print(shown[k], pictures[k], s, s.print(k, lean, lift(k), far), flight, key.takeIf { k == 0 })
                    }
                    for (k in shown.indices.reversed()) if (k != raised) lay(k)
                    if (raised >= 0) lay(raised)
                    s.run { front() }
                }
                val share = worn.share.value
                val now = worn.now
                val old = worn.old
                if (old == null && (now == null || share < 1f)) spine?.let { lying(PocketLayout(wide.toFloat(), look.shape), tilt(), it, sticker, seat()) }
                if (now == null) return@drawBehind
                if (old == null) return@drawBehind shownBy(share) { whole(stood(now)) }
                veiled(1f - eased(share, 0.5f)) { whole(stood(old)) }
                veiled(share) { whole(stood(now)) }
            } },
        )
    }
}

/** The pocket worn, and the one before while the new dissolves over it. */
@Stable
private class Worn(first: PocketArt?) {
    var now by mutableStateOf(first)
        private set
    var old by mutableStateOf<PocketArt?>(null)
        private set
    val share = motionShare(1f)

    /** `art` put on, over the one before; the very first is there at once unless it `comes` over its spine. */
    suspend fun put(art: PocketArt, comes: Boolean) {
        if (art === now) return
        // A draft's own pocket takes its place as it lies: the same one, sharper.
        if (now?.let { it.draft && it.look == art.look && it.colours.film == art.colours.film } == true) {
            now = art
            // The draft may still be coming over its spine.
            share.fadeOn(1f)
            return
        }
        share.snapTo(if (now == null && !comes) 1f else 0f)
        old = now
        now = art
        share.fadeOn(1f)
        old = null
    }
}

/** `draw`, seen through only while `alpha` asks it. */
private inline fun DrawScope.shownBy(alpha: Float, draw: () -> Unit) = if (alpha >= 1f) draw() else veiled(alpha, draw)

/** `draw` seen through as one picture, however far it stands out of its place. */
internal inline fun DrawScope.veiled(alpha: Float, draw: () -> Unit) {
    if (alpha <= 0f) return
    val canvas = drawContext.canvas
    canvas.saveLayer(Rect(Offset.Zero, size).inflate(size.height), Paint().apply { this.alpha = alpha })
    draw()
    canvas.restore()
}

/** `draw` gone from `edge` across on, faded over the stretch before it. */
internal inline fun DrawScope.fadedPast(edge: Float, draw: () -> Unit) {
    val canvas = drawContext.canvas
    canvas.saveLayer(Rect(Offset.Zero, size), Paint())
    draw()
    val from = edge - DS.PaneStyle.fade.toPx()
    drawRect(Brush.horizontalGradient(listOf(DS.Colour.black, DS.Colour.black.copy(alpha = 0f)), from, edge), Offset(from, 0f), Size(size.width - from, size.height), blendMode = BlendMode.DstIn)
    canvas.restore()
}

/** Each print's picture as it is drawn, none for a blank. */
internal fun pictured(prints: List<PilePrint>): List<Shown?> =
    prints.map { p -> (p as? PilePrint.Photo)?.let { Shown(it.image, PocketStyle.printWide / PocketStyle.printTall) } }

/** The picture a windowed pocket shows behind its film. */
internal fun windowed(prints: List<PilePrint>): Shown? =
    ((prints.getOrNull(1) ?: prints.firstOrNull()) as? PilePrint.Photo)?.let { Shown(it.image, PocketStyle.window.width / PocketStyle.window.height) }

/** A lift under this is a print at rest: it keeps its place in the fan's order. */
private const val LIFTED = 0.01f

/** The string a washer holds, loose from the lower one and wound round both. */
internal class PocketString {
    private fun measured(path: String) = PathMeasure().apply { setPath(PathParser().parsePathString(path).toPath(), false) }
    private val loose = measured(PocketStyle.stringLoose)
    private val wound = measured(PocketStyle.stringWound)

    /** What shows of it at `tied` of the way from loose to wound. */
    fun shown(tied: Float): Path {
        val (line, share) = if (tied < 0.5f) loose to 1f - eased(tied * 2) else wound to eased(tied)
        return Path().also { if (share > 0f) line.getSegment(0f, line.length * share, it, true) }
    }
}

/** A pocket as it stands for one frame: `open` its fan, `shut` its closing, seen at `tilt`. */
internal class Stand(
    val l: PocketLayout,
    val art: PocketArt,
    val open: Float,
    val shut: Float,
    val tilt: Tilt,
    val n: Int,
    val sticker: PocketSticker?,
    val seat: Float,
    val string: PocketString,
) {
    private val s = PocketStyle
    val h = art.look.shape.front
    private val sink = eased(shut, 0f, s.sinkBy)
    private val over = if (art.outer == null) 0f else eased(shut, s.flapFrom, s.flapBy)
    private val tied = ((shut - s.tieFrom) / (1f - s.tieFrom)).coerceIn(0f, 1f)
    private val mouth = mouth(open, shut)
    private val wedge = h * sin(Math.toRadians(mouth * (1.0 - tilt.lies))).toFloat()
    val gap = wedge + tilt.deep
    /** Lying down its prints are shut in it: its spine and the sheet over it are all there is to see. */
    val lying = tilt.lies >= SpineStyle.shut

    fun plane() = Plane(l, tilt).move(0f, 0f, -tilt.deep)
    /** The front, hinged at its foot. */
    fun hinged() = hinged(l, tilt, open, shut)

    /** Print `k`'s plane, its own middle at its origin: between the back and the front, sunk as the pocket shuts, `away` over its place along its lean, `up` straight up. */
    fun print(k: Int, sway: Float, lift: Float, away: Float = 0f, up: Float = 0f): Plane {
        val at = l.print(k, n, open, sway * (1f - sink), lift)
        val flat = (at.rect.center - l.origin) / l.unit
        val fromLeft = n - 1 - k
        val side = fromLeft - (n - 1) / 2f
        val x = lerp(flat.x, s.across / 2 + side * 1.5f, sink)
        val y = lerp(flat.y, h / 2 + 4f, sink)
        val lean = lerp(at.lean, if (fromLeft % 2 == 0) -0.5f else 0.7f, sink)
        val low = y - up + s.printTall / 2 + 8f + s.printWide / 2 * abs(sin(Math.toRadians(lean.toDouble()))).toFloat()
        val room = tilt.deep + wedge * (1f - low / h).coerceIn(0.05f, 1f)
        return plane().move(x, y - up, room * (fromLeft + 1) / (s.prints + 1.5f)).roll(lean).move(0f, -away).grow(at.rect.width / (s.printWide * l.unit))
    }

    /** Where the first print stands as the eye sees it, for the flight that lands on it. */
    fun landing(): PilePlace {
        val p = print(0, 0f, 0f)
        val across = p.point(s.printWide / 2, 0f) - p.point(-s.printWide / 2, 0f)
        val down = p.point(0f, s.printTall / 2) - p.point(0f, -s.printTall / 2)
        val at = p.point(0f, 0f)
        val size = Size(across.getDistance(), down.getDistance())
        return PilePlace(Rect(at - Offset(size.width / 2, size.height / 2), size), Math.toDegrees(kotlin.math.atan2(across.y, across.x).toDouble()).toFloat())
    }

    private fun DrawScope.sheet(sheet: PocketSheet, on: Plane) = on(on) {
        translate(sheet.area.left, sheet.area.top) { scale(1 / sheet.scale, 1 / sheet.scale, Offset.Zero) { drawImage(sheet.image) } }
        shaded(tilt, h)
    }

    /** What stands behind the prints: the flap still open, the back, the sides away from the eye, a window's photo. */
    internal fun DrawScope.behind(window: Shown?) {
        // From under it, the front lies behind all the rest.
        if (!hinged().faces()) sheet(art.front, hinged())
        if (over <= 0.5f && !lying) flap()
        if (!lying || !plane().faces()) sheet(art.back, plane())
        sides(facing = false)
        if (art.look.shape == PocketShape.WINDOW && window != null) on(plane()) {
            val at = s.window.inflate(6f)
            picture(window, at)
        }
    }

    /** What stands before them: the sides the eye sees into, the front and its sticker, the flap come over, the string. */
    fun DrawScope.front() {
        sides(facing = true)
        val front = hinged()
        if (front.faces()) {
            sheet(art.front, front)
            if (!lying && sticker != null) canister(sticker, art.look.shape, front.stuck(art.look.shape), seat)
        }
        spine(l, tilt, art.spine, sticker, seat)
        if (art.outer == null) return
        val dark = eased(over, 0.3f, 0.75f) * (1f - eased(over, 0.8f, 1f)) * s.fallShadeMost
        if (dark > 0f) on(front) {
            val deep = art.look.shape.flap + 24f
            drawRect(Brush.verticalGradient(s.fallShade, 1f, 1f + deep), Offset(1f, 1f), Size(s.across - 2, deep), alpha = dark)
        }
        if (over > 0.5f) flap()
        if (art.look.shape == PocketShape.STRING) on(hinged().move(0f, 0f, 2f)) {
            val line = string.shown(tied)
            val stroke = Stroke(s.stringWide, cap = StrokeCap.Round)
            translate(0.4f, 1.1f) { drawPath(line, Color.Black, alpha = 0.4f, style = stroke) }
            drawPath(line, mixed(art.colours.face, s.string, s.stringShare), style = stroke)
        }
    }

    /** The gussets that join the front to the back, each seen from one side alone: over the prints on the one turned to the eye. */
    private fun DrawScope.sides(facing: Boolean) {
        // On the shelf the eye stands between them, and sees neither.
        if (art.look.shape == PocketShape.CLEAR || tilt.deep > 0f) return
        for ((x, faces) in listOf(0f to (tilt.turn < 0f), s.across - 0.5f to (tilt.turn > 0f))) {
            if (faces != facing) continue
            val p = plane()
            val side = Path().apply {
                p.point(x, 1f).let { moveTo(it.x, it.y) }
                p.point(x, 1f, gap).let { lineTo(it.x, it.y) }
                p.point(x, h - 1).let { lineTo(it.x, it.y) }
                close()
            }
            drawPath(side, art.colours.inside)
        }
    }

    /**
     * The flap, a run of bands each hinged on the one before so it bends as paper does: standing behind the back at rest,
     * its tip trailing as it comes over, then lying on the front, a tongue's end gone into its slit.
     */
    private fun DrawScope.flap() {
        val (inner, outer) = (art.inner ?: return) to (art.outer ?: return)
        val bands = s.flapBands
        val band = outer.area.height / bands
        val lag = s.flapLag * sin(PI * over.toDouble().pow(0.9)).toFloat()
        val whole = lerp(s.flapRest, 180f + mouth, over)
        val bend = (if (over > 0f) -lag else s.flapBend) / (bands - 1)
        var y = 0f
        var z = lerp(-0.4f, gap + 1.2f, over)
        val end = if (art.look.shape == PocketShape.TUCK) lerp(outer.area.height, TUCKED, tied) else outer.area.height
        for (i in 0 until bands) {
            val angle = whole + lag * 0.62f + bend * i
            val t = Math.toRadians(angle.toDouble())
            val at = plane().move(s.across / 2, y, z).pitch(-angle).move(-s.across / 2, 0f)
            y -= (cos(t) * band).toFloat()
            z += (sin(t) * band).toFloat()
            val out = cos(t - Math.toRadians(tilt.rise.toDouble())) < 0
            val dark = if (over > 0f && over < 1f) (0.6f + 0.4f * abs(cos(t - 0.35)).toFloat()).let { ColorFilter.tint(Color(it, it, it), BlendMode.Modulate) } else null
            val image = (if (out) outer else inner).image
            // Each band runs a hair under the next, so no seam shows between them; sheer paper would show the overlap instead.
            val under = if (art.look.paper.body < 1f) 0f else 0.7f
            val from = i * band
            val to = min(from + band + under, end)
            if (out && to <= from) continue
            val high = ((if (out) to - from else band + under) * art.scale).roundToInt().coerceAtLeast(1)
            val top = if (out) (from * art.scale).roundToInt() else max(0, image.height - ((from + band + under) * art.scale).roundToInt())
            on(at) {
                withTransform({
                    translate(outer.area.left, if (out) 0f else -band - under)
                    scale(1 / art.scale, (if (out) -1 else 1) / art.scale, Offset.Zero)
                }) {
                    val size = IntSize(image.width, min(high, image.height - top))
                    drawImage(image, IntOffset(0, top), size, IntOffset.Zero, size, colorFilter = dark)
                }
            }
        }
    }

}

private inline fun DrawScope.on(plane: Plane, crossinline draw: DrawScope.() -> Unit) = withTransform({ transform(plane.seen()) }) { draw() }

/** A canister's sticker pressed on a pocket of `shape` as far as `seat`, its middle where `at` lays it. */
private fun DrawScope.canister(sticker: PocketSticker, shape: PocketShape, at: Matrix, seat: Float) {
    if (seat <= 0f) return
    val grow = lerp(PocketStyle.stickerFrom, 1f, seat) * shape.stickerTall / sticker.art.height
    withTransform({
        transform(at)
        scale(grow, grow, Offset.Zero)
        translate(-sticker.art.center.x, -sticker.art.center.y)
    }) { drawImage(sticker.image, alpha = min(1f, seat * 2)) }
}

/** The dark a sheet `h` tall goes into as its pocket lies down: whole at its far edge, none at its foot. */
private fun DrawScope.shaded(tilt: Tilt, h: Float) {
    val s = SpineStyle
    val dark = ((tilt.rise - s.shadeFrom) / (s.shadeBy - s.shadeFrom)).coerceIn(0f, 1f)
    if (dark > 0f) drawRect(
        Brush.verticalGradient(0.14f to DS.Colour.ground, 0.45f to DS.Colour.ground.copy(alpha = 0.8f), 1f to DS.Colour.ground.copy(alpha = 0f), startY = -s.over, endY = h),
        Offset(-s.air, -s.over), Size(PocketStyle.across + 2 * s.air, h + s.over), alpha = dark,
    )
}

/** The spine of the pocket `l` lays, its canister lying in it as much as `seat`; not drawn while it faces away. */
internal fun DrawScope.spine(l: PocketLayout, tilt: Tilt, spine: PocketSpine, sticker: PocketSticker?, seat: Float) {
    if (tilt.deep <= 0f) return
    val at = spined(l, tilt)
    if (!at.faces()) return
    on(at) {
        val by = 1 / spine.sheet.scale
        scale(by, by * tilt.deep / SpineStyle.deep, Offset.Zero) { drawImage(spine.sheet.image) }
    }
    if (sticker != null) canister(sticker, l.shape, at.slid(l.shape), seat)
}

/** The pocket `l` lays, lying on the shelf before its sheets are made: its spine, and its colour going into the dark behind. */
internal fun DrawScope.lying(l: PocketLayout, tilt: Tilt, spine: PocketSpine, sticker: PocketSticker?, seat: Float) {
    val front = hinged(l, tilt, 0f)
    val h = l.shape.front
    val sees = front.faces()
    on(if (sees) front else Plane(l, tilt).move(0f, 0f, -tilt.deep)) {
        drawRect(if (sees) spine.colours.face else spine.colours.inside, Offset.Zero, Size(PocketStyle.across, h))
        shaded(tilt, h)
    }
    spine(l, tilt, spine, sticker, seat)
}

/** One print at its place: its white border and its picture, blank, or a ghost's outline; left out while its flight flies. */
internal fun DrawScope.print(print: PilePrint, picture: Shown?, s: Stand, at: Plane, flight: Flight? = null, key: String? = null) {
    if (key != null && flight?.flies(key) == true) return
    val style = PocketStyle
    val down = if (key == null || flight == null) 0f else flight.setDown(key)
    if (down > 0f && flight != null) s.landing().let { with(flight) { drawAir(it.rect, it.lean, style.printCorner * s.l.unit, down) } }
    val grow = 1f + (FlightStyle.lift - 1f) * down
    val box = Rect(Offset(-style.printWide / 2, -style.printTall / 2), Size(style.printWide, style.printTall))
    withTransform({
        transform(at.seen())
        scale(grow, grow, Offset.Zero)
    }) {
        val corner = CornerRadius(style.printCorner)
        if (print == PilePrint.Outline) {
            val unit = s.l.unit
            val line = RollStyle.sleeveLine.toPx() / unit
            val dashes = PathEffect.dashPathEffect(floatArrayOf(RollStyle.sleeveDash.toPx() / unit, RollStyle.sleeveGap.toPx() / unit))
            drawRoundRect(DS.Colour.ground, box.topLeft, box.size, corner)
            return@withTransform drawRoundRect(PileStyle.outline, box.topLeft + Offset(line / 2, line / 2), Size(box.width - line, box.height - line), corner, Stroke(line, pathEffect = dashes))
        }
        val soft = s.art.print
        translate(box.left + soft.area.left, box.top + soft.area.top) { scale(1 / s.art.scale, 1 / s.art.scale, Offset.Zero) { drawImage(soft.image) } }
        drawRoundRect(style.paper, box.topLeft, box.size, corner)
        val inner = box.deflate(style.printBorder)
        if (picture == null) drawRect(style.blank, inner.topLeft, inner.size) else picture(picture, inner)
        translate(box.left, box.top) { drawRoundRect(style.gloss, Offset.Zero, box.size, corner) }
    }
}

/** `picture` filling `at`: a shader, so its edges are smooth however it leans and no layer is cut. */
internal fun DrawScope.picture(picture: Shown, at: Rect) {
    val fill = at.width / picture.crop.width
    translate(at.left - picture.crop.left * fill, at.top - picture.crop.top * fill) {
        scale(fill, fill, Offset.Zero) { drawRect(picture.brush, picture.crop.topLeft, Size(picture.crop.width, at.height / fill)) }
    }
}

/** A pocket's first print told to the flight under `key` where `place` lays it, and its front, drawn over what lands there. */
@Composable
private fun Modifier.pocketFlight(flight: Flight, key: String, front: DrawScope.() -> Unit, place: () -> PilePlace): Modifier {
    val owner = remember { Any() }
    val drawn by rememberUpdatedState(front)
    val cover = remember { CoverLook { drawn() } }
    val laid by rememberUpdatedState(place)
    val density = LocalDensity.current
    DisposableEffect(flight, key) {
        onDispose {
            flight.left(key, owner)
            flight.uncovered(key, owner)
        }
    }
    return onGloballyPositioned {
        val box = it.wholeInRoot()
        val print = laid()
        val unit = box.width / PocketStyle.wide
        val look = with(density) { PrintLook(Corners((PocketStyle.printCorner * unit).toDp()), print.lean, (PocketStyle.printBorder * unit).toDp(), PocketStyle.paper) }
        flight.lies(key, owner, print.rect.translate(box.topLeft), look, null)
        flight.covered(key, owner, box, cover)
    }
}
