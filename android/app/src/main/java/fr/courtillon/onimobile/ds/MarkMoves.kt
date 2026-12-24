package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * How ONI's mark moves while the app works, each saying what is done, one cycle `seconds` long. Every cycle leaves the
 * mark at rest and comes back to it, so one follows another with no jump.
 */
enum class MarkMove(val seconds: Float) {
    /** Any work with no movement of its own: the half disc cocks, sweeps the ring round and snaps back. */
    LEVER(1.7f),
    /** A file read: the ring springs open into a strip of film, two frames run by, it winds back. */
    FILM(2.7f),
    /** The black looked for: the dashes shut round the disc as an iris, then spring open. */
    APERTURE(1.95f),
    /** A conversion: the half disc turns over as a page, from the dark side to the light one and back. */
    PAGE(2.7f),
    /** A measure: the half disc swings as a meter's needle, the dashes it points at leaping up. */
    METER(3.2f),
}

/** Where a mark stands in its movement: the cycle under way run out faster when another is asked, then that one begun. */
internal class MarkClock(var move: MarkMove, var counted: Boolean) {
    /** Seconds into the cycle, and since the mark came. */
    var at = 0f
        private set
    var age = 0f
        private set
    /** How far the dashes not lit yet are put out: a count begun on a mark already there takes its light away slowly. */
    var dimmed = 1f
        private set

    fun step(dt: Float, asked: MarkMove, counts: Boolean) {
        age += dt
        dimmed = (dimmed + dt / DS.SpinnerStyle.dims).coerceAtMost(1f)
        val other = asked != move || counts != counted
        at += dt * if (other) DS.SpinnerStyle.hurry else 1f
        if (at < move.seconds) return
        at = if (other) 0f else at % move.seconds
        if (counts && !counted) dimmed = 0f
        move = asked
        counted = counts
    }
}

private const val TURN = (2 * PI).toFloat()
private const val HALF = PI.toFloat()
private const val DEG = HALF / 180f

/** `t` as a share of the way from `a` to `b`. */
private fun share(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
private fun soft(x: Float) = x * x * (3 - 2 * x)
private fun both(x: Float) = if (x < 0.5f) 4 * x * x * x else 1 - (2 - 2 * x).pow(3) / 2
private fun out(x: Float) = 1 - (1 - x).pow(3)

/** A spring let go at rest from 0 onto 1, `f` swings a second dying at `d`: it passes its mark, then lies on it. */
internal fun landed(t: Float, f: Float, d: Float): Float {
    if (t <= 0) return 0f
    val w = TURN * f
    return 1 - exp(-d * t) * (cos(w * t) + d / w * sin(w * t))
}

/** A knock at 0, swinging back to nothing. */
private fun knock(t: Float, f: Float, d: Float) = if (t <= 0) 0f else exp(-d * t) * sin(TURN * f * t)

/** Drawn back before it leaves, by `s`; `swung`, passing its mark as much as it lands. */
private fun cocked(x: Float, s: Float) = x * x * ((s + 1) * x - s)
private fun swung(x: Float, s: Float) = if (x < 0.5f) cocked(2 * x, s) / 2 else 1 - cocked(2 - 2 * x, s) / 2

private inline fun pace(t: Float, f: (Float) -> Float) = (f(t + 0.008f) - f(t - 0.008f)) / 0.016f

/** What a spring still holds put out by the end of a cycle of `whole` seconds. */
private fun settled(v: Float, t: Float, whole: Float) = v * (1 - soft(share(t, whole - 0.22f, whole)))

/** How near two directions are, 1 to 0 over about `reach`. */
private fun near(a: Float, b: Float, reach: Float): Float {
    val off = abs(((a - b) % TURN + TURN * 1.5f) % TURN - HALF)
    return exp(-(off / reach).pow(2))
}

/** ONI's mark drawn in any movement, in units of its radius about its centre. */
internal class MarkPen {
    private val s = DS.SpinnerStyle
    private val ring = s.ringAt
    private val wide = s.ringStroke
    private val reach = s.dash / 2 * DEG
    private val long = 2 * reach * ring
    private val pitch = TURN / s.dashes
    private val path = Path()
    /** The half disc's outline, its rounded corners included. */
    private val half: List<Offset> = PathParser().parsePathString(OpeningStyle.disc).toPath().let { disc ->
        val m = PathMeasure().apply { setPath(disc, true) }
        List(POINTS) { (m.getPosition(m.length * it / POINTS) - OpeningStyle.centre) / LOGO }
    }

    private lateinit var on: DrawScope
    private var ink = Color.Unspecified
    private var count: Float? = null

    /** The mark `t` seconds into `move`; a `count` holds the ring still and lights its dashes in turn, as far as `dimmed`. */
    fun DrawScope.mark(move: MarkMove, t: Float, count: Float?, ink: Color, dimmed: Float) {
        on = this
        this@MarkPen.ink = ink
        this@MarkPen.count = count
        val r = size.minDimension / 2
        withTransform({
            translate(size.width / 2, size.height / 2)
            scale(r, r, Offset.Zero)
        }) {
            if (count != null) lights(count, dimmed)
            when (move) {
                MarkMove.LEVER -> lever(t)
                MarkMove.FILM -> film(t)
                MarkMove.APERTURE -> aperture(t)
                MarkMove.PAGE -> page(t)
                MarkMove.METER -> meter(t)
            }
        }
    }

    /** A dash of the ring at `angle` from the top: out at `r`, `thick` and `far` times its own. */
    private fun dash(angle: Float, r: Float = ring, alpha: Float = 1f, thick: Float = 1f, far: Float = 1f) {
        val a = reach * thick * far
        on.drawArc(ink, (angle - a) / DEG - 90f, 2 * a / DEG, false, Offset(-r, -r), Size(r * 2, r * 2), alpha.coerceIn(0f, 1f), Stroke(wide * thick, cap = StrokeCap.Round))
    }

    /** A dash drawn out by its own speed: longer and thinner, as much ink. */
    private fun trailing(angle: Float, speed: Float, r: Float) {
        val far = 1 + 1.3f * tanh(abs(speed) * 0.075f)
        dash(angle, r, thick = far.pow(-0.45f), far = far)
    }

    /** A straight dash, anywhere. */
    private fun bar(x: Float, y: Float, angle: Float, length: Float, thick: Float, alpha: Float = 1f) {
        val by = Offset(cos(angle), sin(angle)) * (length / 2)
        on.drawLine(ink, Offset(x, y) - by, Offset(x, y) + by, thick, StrokeCap.Round, alpha = alpha.coerceIn(0f, 1f))
    }

    private fun lights(count: Float, dimmed: Float) {
        for (i in 0 until s.dashes) {
            val x = dashLit(i, count)
            val leap = sin(HALF * x)
            dash(i * pitch, ring + 0.16f * leap, lerp(1f, lerp(s.unlit, 1f, x), dimmed), 1 + 0.5f * leap, 1 / (1 + 0.5f * leap))
        }
    }

    /** The half disc, each of its points laid by `to`. */
    private inline fun shape(alpha: Float = 1f, to: (Offset) -> Offset) {
        path.rewind()
        half.forEachIndexed { i, p -> to(p).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
        path.close()
        on.drawPath(path, ink, alpha.coerceIn(0f, 1f))
    }

    /** The half disc turned by `angle`, its tips trailing behind its middle at `speed`. */
    private fun blade(angle: Float, speed: Float = 0f, sx: Float = 1f, sy: Float = sx) {
        val lag = 0.52f * tanh(speed * 0.055f)
        shape { p ->
            val a = angle - lag * (hypot(p.x, p.y) / s.disc).pow(1.6f)
            val x = p.x * sx
            val y = p.y * sy
            Offset(x * cos(a) - y * sin(a), x * sin(a) + y * cos(a))
        }
    }

    private fun lever(t: Float) {
        val far = 120 * DEG
        fun push(t: Float) = far * (cocked(share(t, 0f, 0.52f), 1.9f) + 0.2f * knock(t - 0.52f, 2.1f, 6f))
        fun back(t: Float) = far * landed(t - 0.82f, 1.9f, 5.2f) + 12 * DEG * sin(HALF * share(t, 0.66f, 0.9f))
        fun disc(t: Float) = (if (t < 0.52f) push(t) else far + 0.3f * (push(t) - far)) - back(t)
        fun round(t: Float) = max(0f, push(t)) - 9 * DEG * knock(t - 0.9f, 2.4f, 6f)
        // Pushed as a chain: each dash follows the one before it.
        if (count == null) for (i in 0 until s.dashes) {
            val late = t - (i + 9) % s.dashes * 0.009f
            trailing(i * pitch + round(late), pace(late, ::round), ring + 0.07f * knock(t - 0.5f - i * 0.008f, 2.6f, 6f))
        }
        blade(settled(disc(t), t, MarkMove.LEVER.seconds), pace(t, ::disc), 1 - 0.1f * knock(t - 0.5f, 2.8f, 6f))
    }

    private fun meter(t: Float) {
        fun needle(t: Float): Float {
            var a = 0f
            for (k in swings.indices step 2) a += swings[k + 1] * DEG * landed(t - swings[k], 1.55f, 5f)
            return a
        }
        val speed = pace(t, ::needle)
        val lit = soft(share(t, 0f, 0.2f)) * (1 - soft(share(t, 2.6f, 3.15f)))
        val aim = needle(t - 0.035f) + TURN / 4
        if (count == null) for (i in 0 until s.dashes) {
            val q = near(i * pitch, aim, 0.5f) * lit
            dash(i * pitch, ring + 0.24f * q, lerp(1f, 0.2f + 0.8f * q, lit), 1 + 0.4f * q, 1 + 0.35f * q)
        }
        val drawn = tanh(abs(speed) * 0.06f)
        blade(settled(needle(t), t, MarkMove.METER.seconds), speed, 1 + 0.12f * drawn, 1 - 0.1f * drawn)
    }

    private fun aperture(t: Float) {
        val whole = MarkMove.APERTURE.seconds
        fun shut(t: Float) = landed(t - 0.26f, 2.3f, 9.5f) - landed(t - 0.95f, 1.75f, 5.5f)
        fun turned(t: Float) = -115 * DEG * shut(t)
        val swell = 0.13f * sin(HALF * share(t, 0f, 0.3f))
        val f = settled(shut(t), t, whole)
        val g = max(0f, f)
        val shiver = 0.012f * sin(t * 70) * share(t, 0.55f, 0.7f) * (1 - share(t, 0.85f, 0.95f))
        val speed = pace(t, ::turned)
        if (count == null) {
            val turn = settled(turned(t), t, whole)
            val r = lerp(ring, 0.47f, f) + swell + shiver
            val far = 1 + 0.9f * tanh(abs(speed) * 0.07f)
            for (i in 0 until s.dashes) {
                val a = i * pitch + turn
                if (abs(f) < 0.02f) dash(a, r, far = far)
                else bar(sin(a) * r, -cos(a) * r, a + 27 * DEG * g, lerp(long, 0.24f, g) * far, lerp(wide, 0.12f, g) / far.pow(0.4f))
            }
        }
        blade(settled(turned(t - 0.05f), t, whole) * 0.32f, speed * 0.5f, max(0.3f, 1 - 0.62f * f + swell))
    }

    private fun page(t: Float) {
        val whole = MarkMove.PAGE.seconds
        // Lifted, thrown over, then bounced where it lands.
        fun thrown(t: Float) = when {
            t <= 0f -> 0f
            t < 0.7f -> share(t, 0f, 0.7f).let { lerp(cocked(it, 1.9f), both(it), 0.4f) }
            else -> 1 - 0.17f * exp(-6 * (t - 0.7f)) * abs(sin(TURN * 1.9f * (t - 0.7f)))
        }
        // The further from its hinge, the later: the page bends.
        val bend = 0.13f * if (t > 0.7f && t < 1.3f || t > 2f) 0.55f else 1f
        fun lifted(x: Float) = (t - bend * (x / s.disc).pow(1.5f)).let { settled(HALF * (thrown(it) - thrown(it - 1.3f)), t, whole) }
        val angle = lifted(0.3f)
        val first = t - 0.74f
        val second = t - 2.04f
        if (count == null) {
            val side = cos(angle)
            val told = sqrt(sin(HALF * (t / whole)).coerceAtLeast(0f))
            for (i in 0 until s.dashes) {
                val x = sin(i * pitch)
                val hit = 0.3f * knock(first - (1 + x) * 0.06f, 2.6f, 6f) * max(0.12f, -x) + 0.3f * knock(second - (1 - x) * 0.06f, 2.6f, 6f) * max(0.12f, x)
                val h = settled(hit, t, whole)
                dash(i * pitch, ring + h, 1 - 0.8f * (1 - soft((0.5f + x * side * 1.6f).coerceIn(0f, 1f))) * told, 1 + h * 1.4f, 1 + abs(h) * 2)
            }
        }
        val pushed = 0.07f * (knock(second, 2.6f, 6f) - knock(first, 2.6f, 6f))
        val squashed = 1 + 0.16f * (knock(first, 3f, 7f) + knock(second, 3f, 7f))
        val eye = if (count == null) 0.85f else 0.51f
        shape(1 - 0.2f * abs(sin(angle))) { p ->
            val a = lifted(max(0f, p.x))
            val k = 1 / (1 - max(-0.4f, p.x * sin(a)) * eye)
            Offset(p.x * cos(a) * k + pushed, p.y * k * squashed)
        }
    }

    private fun film(t: Float) {
        val whole = MarkMove.FILM.seconds
        fun opened(t: Float) = landed(t - 0.24f, 2.1f, 8.5f) - landed(t - 1.62f, 2.3f, 9f)
        fun run(t: Float) = 2 * FRAME * (swung(share(t, 0.62f, 1.42f), 1.5f) + 0.045f * knock(t - 1.42f, 3.2f, 7f))
        fun wound(t: Float) = -120 * DEG * out(share(t, 1.7f, 2.62f))
        val cock = -0.2f * sin(HALF * share(t, 0f, 0.26f))
        val gone = run(t) % FRAME
        val blur = tanh(pace(t, ::run) * 0.16f)
        val open = opened(t).coerceIn(0f, 1f)
        val from = if (count == null) 0.84f else 0.4f
        val to = if (count == null) 1.12f else 0.72f
        fun edge(x: Float) = 1 - soft(share(abs(x), from, to)) * if (count == null) open else 1f
        if (count == null) {
            val spun = 1 + 0.7f * tanh(abs(pace(t, ::wound)) * 0.07f)
            val r = ring * (1 - 0.1f * sin(HALF * share(t, 0f, 0.3f)))
            for (i in 0 until s.dashes) {
                val j = (i + 3) % s.dashes
                val top = j < 6
                val k = if (top) j else 11 - j
                // The strip's ends whip: the further from its middle, the later.
                val o = settled(opened(t - 0.03f * abs(k - 2.5f)), t, whole)
                val flat = o.coerceIn(0f, 1f)
                val extra = 15 * DEG * o + cock + wound(t)
                val a = i * pitch + extra
                var x = (k - 2.5f) * FRAME / 6 - gone
                if (x < -FRAME / 2) x += FRAME
                if (x > FRAME / 2) x -= FRAME
                val y = (0.86f + 0.05f * blur) * if (top) -1 else 1
                val px = lerp(sin(a) * r, x, o)
                val py = lerp(-cos(a) * r, y, o)
                val lean = if (top) lerp((if (i > 6) i * pitch - TURN else i * pitch) + extra, 0f, flat) else lerp(a, HALF, flat)
                bar(px, py, lean, lerp(long, 0.05f + 0.34f * blur, flat) * lerp(spun, 1f, flat), lerp(wide, 0.165f - 0.05f * blur, flat), edge(px))
            }
        }
        val o = settled(opened(t), t, whole)
        val drawn = o.coerceIn(0f, 1f) * blur
        val size = if (count == null) 1f else 0.78f
        // The half disc squares into half a frame, drawn out and leaning with its speed; the next one follows it in.
        fun frame(off: Float) {
            val seen = edge(0.37f - off)
            if (seen > 0.01f) shape(seen) { p ->
                val m = max(abs(p.x) / 0.74f, abs(p.y) / 0.5f).takeIf { it > 0f } ?: 1f
                val x = lerp(p.x, p.x / m, o.coerceIn(0f, 1f))
                val y = lerp(p.y, p.y / m, o)
                Offset((x * (1 + 0.5f * drawn) + y * 0.5f * drawn - off) * size * (1 + 0.12f * cock), y * (1 - 0.14f * drawn) * size)
            }
        }
        if (t < 0.6f || t > 1.6f) return frame(0f)
        frame(gone)
        frame(gone - FRAME)
    }

    private companion object {
        const val POINTS = 64
        /** The logo's radius in its own units, and a frame's pitch on the strip in the mark's. */
        const val LOGO = 32f
        const val FRAME = 2.16f
        /** The needle's swings: when, in seconds, then by how many degrees; they add up to none. */
        val swings = floatArrayOf(0.05f, 160f, 0.75f, -245f, 1.45f, 165f, 2.1f, -80f)
    }
}
