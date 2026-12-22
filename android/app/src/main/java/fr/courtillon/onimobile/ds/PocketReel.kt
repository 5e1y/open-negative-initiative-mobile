package fr.courtillon.onimobile.ds

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** A place a spring leads to `to`: led elsewhere on its way it keeps its speed, so one gesture runs into the next. */
internal class Swung(var at: Float, var swings: Float, var damping: Float) {
    var to = at
    var speed = 0f

    fun step(dt: Float) {
        val w = 2 * PI.toFloat() * swings
        speed += (w * w * (to - at) - 2 * damping * w * speed) * dt
        at += speed * dt
    }

    fun set(v: Float) {
        at = v
        to = v
        speed = 0f
    }

    /** At rest, on a course `scale` long. */
    fun still(scale: Float = 1f) = abs(to - at) < ReelStyle.rest * scale && abs(speed) < ReelStyle.restSpeed * scale
}

/** How high over the foot a pocket's prints stand at rest, and to be clear of its edge. */
private val PocketShape.stands get() = front - sunk
private val PocketShape.clears get() = front + PocketStyle.printTall - PocketStyle.out + lip + ReelStyle.clear + (1 - ReelStyle.fanOut) * PocketStyle.sunk

/**
 * The pocket in the hand, changed for another (owner, 2026-12-22): its prints and its sticker are kept, they come out, the
 * pockets pass under them as on a belt, and they go into the one it stops on. Another paper is the same pocket turned over.
 * It never waits still for a pocket being made: what is ready passes, the rest follows.
 */
@Stable
internal class PocketReel(first: PocketLook, private val ready: ((PocketLook) -> Boolean)? = null) {
    /** A place on the belt: a shape, and its papers by the half turns that show them. */
    private class Slot(val shape: PocketShape, var papers: Map<Int, PocketPaper>)

    private val s = ReelStyle
    private var belt = mapOf(0 to Slot(first.shape, mapOf(0 to first.paper)))
    /** The place it is going to, and how many half turns the pocket there has made. */
    private var goal = 0
    private var half = 0
    private val along = Swung(0f, s.beltSwings, s.beltDamping)
    private val turn = Swung(0f, s.turnSwings, s.turnDamping)
    private val rise = Swung(first.shape.stands, s.riseSwings, s.riseDamping)
    private val fan = Swung(1f, s.fanSwings, s.fanDamping)
    private val peel = Swung(0f, s.peelSwings, s.peelDamping)
    private val spot = first.shape.run { listOf(stickerAt.x, stickerAt.y - front, stickerTall).map { Swung(it, s.spotSwings, s.spotDamping) } }
    private var high = 0f
    /** The prints are out, then on their way back in; when they landed, in seconds ago. */
    private var out = false
    private var falling = false
    private var landed = 10f
    private val casts = HashMap<PocketLook, PocketCast>()
    /** Without motion the new pocket dissolves over this one. */
    private var before: PocketLook? = null
    private var veil = 1f

    /** The look asked for last. */
    var look = first
        private set
    /** The look in front of the eye, as its pockets pass; then the one its prints last went into. */
    var facing by mutableStateOf(first)
        private set
    var worn by mutableStateOf(first)
        private set
    /** The looks it has yet to show, in their order: what it needs made. */
    var asked by mutableStateOf(listOf(first))
        private set

    /** `art` made for `look`, seen `wide` pixels across. */
    fun made(look: PocketLook, art: PocketArt, sticker: PocketSticker?, wide: Float) {
        casts[look] = PocketCast(art, sticker, wide)
    }

    /** Whether `look` is made; `ready` says so in a test, which draws nothing. */
    fun has(look: PocketLook) = ready?.invoke(look) ?: (look in casts)

    /** Changed for the last of `looks`, the others passing before it: `side` 1 when they come from the right, -1 from the left. */
    fun go(looks: List<PocketLook>, side: Int, reduced: Boolean) {
        val to = looks.last()
        if (to == look) return
        val from = look
        look = to
        when {
            reduced -> {
                before = if (veil < 1f) before else from
                veil = 0f
                lie(to)
            }
            to.shape == from.shape && !out -> {
                half++
                val slot = belt.getValue(goal)
                belt = mapOf(goal to slot.apply { papers = papers + (half to to.paper) })
                asked = listOf(from, to)
            }
            else -> {
                val at = along.at.roundToInt()
                // The one in front keeps the paper it shows, whatever was still to come.
                val front = belt[at] ?: belt.getValue(goal)
                front.papers = mapOf(0 to paper(front))
                turn.at -= 180f * (turn.at / 180f).roundToInt()
                half = 0
                turn.to = 0f
                along.to = at.toFloat()
                belt = belt.filterKeys { (it - at) * side <= 0 } + looks.mapIndexed { k, l -> at + (k + 1) * side to Slot(l.shape, mapOf(0 to l.paper)) }
                goal = at + looks.size * side
                along.swings = if (looks.size > 1) s.runSwings else s.beltSwings
                high = max(front.shape.clears, looks.maxOf { it.shape.clears })
                out = true
                falling = false
                asked = listOf(PocketLook(front.shape, paper(front))) + looks
            }
        }
    }

    /** Laid whole on `look`, nothing of it moving. */
    private fun lie(look: PocketLook) {
        belt = mapOf(0 to Slot(look.shape, mapOf(0 to look.paper)))
        goal = 0
        half = 0
        out = false
        falling = false
        for (m in listOf(along, turn, peel)) m.set(0f)
        fan.set(1f)
        rise.set(look.shape.stands)
        spots(look.shape).forEachIndexed { k, v -> spot[k].set(v) }
        asked = listOfNotNull(before, look)
    }

    private fun spots(shape: PocketShape) = listOf(shape.stickerAt.x, shape.stickerAt.y - shape.front, shape.stickerTall)

    /** The paper slot `it` shows at the turn it has made. */
    private fun paper(it: Slot): PocketPaper = it.papers[(turn.at / 180f).roundToInt()] ?: it.papers.maxBy { p -> p.key }.value
    private fun shown(it: Slot) = PocketLook(it.shape, paper(it))

    /** `dt` seconds on, the pocket `shut` so far, `flown` while it is on its way from Home or back; true as its prints land. */
    fun step(dt: Float, shut: Float, flown: Boolean): Boolean {
        val target = belt.getValue(goal)
        if (veil < 1f) {
            if (has(look)) veil = (veil + dt * 1000 / DS.Motion.crossfadeMs).coerceAtMost(1f)
            if (veil == 1f) before = null
        }
        if (out && shut < s.opens) {
            rise.to = high
            peel.to = 1f
            // As far along as its pockets are made.
            if (rise.at > high - s.out) {
                val side = if (goal > along.at) 1 else -1
                var to = along.to.roundToInt()
                while (to != goal && belt[to + side]?.let { has(shown(it)) } == true) to += side
                along.to = to.toFloat()
            }
            if (along.to.roundToInt() == goal && abs(along.at - goal) < s.near) {
                out = false
                falling = true
                belt = mapOf(goal to target)
                asked = listOf(look)
            }
        }
        if (!out) {
            rise.to = target.shape.stands
            peel.to = 0f
        }
        rise.swings = if (out) s.riseSwings else s.dropSwings
        rise.damping = if (out) s.riseDamping else s.dropDamping
        if (has(look) && target.papers.containsKey(half)) turn.to = half * 180f
        fan.to = when {
            out -> s.fanOut
            flown -> s.fanFlown
            abs(half * 180f - turn.at) > 60f -> s.fanTurned
            else -> 1f
        }
        spots(target.shape).forEachIndexed { k, v -> spot[k].to = v }
        var left = dt
        while (left > 0f) {
            val by = minOf(left, s.step)
            for (m in listOf(along, turn, rise, fan, peel) + spot) m.step(by)
            left -= by
        }
        landed += dt
        val front = shown(belt[along.at.roundToInt()] ?: target)
        if (front != facing) facing = front
        val lands = falling && rise.at <= rise.to + 1f
        if (lands) {
            falling = false
            landed = 0f
        }
        if (!out && !falling && veil == 1f && worn != look && abs(turn.to - turn.at) < 4f && turn.to == half * 180f) {
            worn = look
            asked = listOf(look)
            casts.keys.retainAll(setOf(look))
        }
        return lands
    }

    /** Whether pockets pass, on either side of the one in the middle. */
    val passes: Boolean get() = out || !along.still()

    /** Whether nothing of it moves. */
    val still: Boolean
        get() = !out && !falling && veil == 1f && landed > 1f && along.still() && fan.still() && peel.still() && turn.still(180f) && turn.to == half * 180f && rise.still(100f) && spot.all { it.still(100f) }

    /** Drawn with its foot and its turn as `base` says, `open` as it stands on Home, `shut` on its prints. */
    fun DrawScope.draw(base: PocketPose, open: Float, shut: Float, prints: List<PilePrint>, pictures: List<Shown?>, behind: Shown?) {
        val old = before
        if (old != null) {
            veiled(1f - eased(veil, 0.5f)) { still(old, base, open, shut, prints, pictures, behind) }
            veiled(veil) { still(look, base, open, shut, prints, pictures, behind) }
            return
        }
        val lean = (along.speed * s.leanTake).coerceIn(-s.leanMost, s.leanMost)
        val spread = open * fan.at
        val lifted = !peel.still() || spot.any { !it.still(100f) } || peel.to > 0f
        val at = along.at.roundToInt()
        val angle = turn.at - 180f * (turn.at / 180f).roundToInt()
        val edge = abs(sin(Math.toRadians(angle.toDouble()))).toFloat()
        val unit = (casts.values.firstOrNull() ?: return).unit * base.scale
        val lower = base.copy(foot = base.foot + Offset(0f, knocked(landed) * s.knock * unit))
        class Passing(val cast: PocketCast, val pose: PocketPose, val stand: Stand)
        val passing = belt.entries.sortedByDescending { abs(it.key - along.at) }.mapNotNull { (i, slot) ->
            val d = i - along.at
            val cast = casts[shown(slot)]?.takeIf { abs(d) < s.sight } ?: return@mapNotNull null
            val pose = PocketPose(
                lower.foot + Offset(d * s.apart, d * d * s.passLow) * unit,
                lower.scale * (1f - s.passSmall * d * d + s.turnNear * edge),
                Tilt(base.tilt.rise, base.tilt.turn + angle - d * s.passTurn),
            )
            Passing(cast, pose, cast.stand(pose.tilt, spread, shut, if (lifted) 0f else 1f))
        }
        for (p in passing) p.cast.run { standing(p.pose) { p.stand.run { behind(behind) } } }
        // The prints keep to the middle while the pockets pass, and turn over with the one that holds them.
        val front = casts[shown(belt[at] ?: belt.getValue(goal))] ?: passing.lastOrNull()?.cast ?: return
        val hold = lower.copy(scale = lower.scale * (1f + s.turnNear * edge), tilt = Tilt(base.tilt.rise, base.tilt.turn + angle))
        val stand = front.stand(hold.tilt, spread, shut, 0f)
        val up = rise.at - stand.art.look.shape.stands
        front.run { standing(hold) { for (k in prints.indices.reversed()) print(prints[k], pictures[k], stand, stand.print(k, -lean, 0f, up = up)) } }
        for (p in passing) p.cast.run { standing(p.pose) { p.stand.run { front() } } }
        val sticker = front.sticker ?: return
        if (lifted) {
            val plane = stand.hinged()
            val y = spot[1].at + stand.h
            val on = plane.point(spot[0].at, y)
            val down = (plane.point(spot[0].at, y + 1f) - on).getDistance()
            sticker(
                sticker,
                StickerAt(
                    front.out(on, hold) - Offset(0f, s.peelUp * peel.at * unit),
                    down * spot[2].at * hold.scale * (1f + s.peelGrow * peel.at),
                    PocketStyle.stickerLean + s.peelLean * peel.at + lean,
                ),
            )
        }
    }

    /** `look`'s pocket at rest, as `draw` lays one that nothing moves. */
    private fun DrawScope.still(look: PocketLook, base: PocketPose, open: Float, shut: Float, prints: List<PilePrint>, pictures: List<Shown?>, behind: Shown?) {
        val cast = casts[look] ?: return
        val stand = cast.stand(base.tilt, open, shut)
        cast.run {
            standing(base) {
                stand.run { behind(behind) }
                for (k in prints.indices.reversed()) print(prints[k], pictures[k], stand, stand.print(k, 0f, 0f))
                stand.run { front() }
            }
        }
    }
}
