package fr.courtillon.onimobile.ui

import android.graphics.Rect as AndroidRect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import fr.courtillon.onimobile.roll.Recent
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.catchOn
import fr.courtillon.onimobile.ds.letGo
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.roll.Develop
import fr.courtillon.onimobile.roll.DevelopPhase
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Whether the view stands at fit: told fitted, or within `DS.EditorStyle.pageFitSlack` of it as a pinch left it. */
internal fun atFit(fitted: Boolean?, magnified: Double?): Boolean =
    fitted != false || (magnified != null && abs(magnified - 1.0) <= DS.EditorStyle.pageFitSlack)

/** Whether a run of `dx` along and `dy` down, past the slop, is a page rather than nothing. */
internal fun pages(dx: Float, dy: Float): Boolean =
    abs(dx) >= abs(dy) * if (dy > 0f) DS.EditorStyle.pageLeanDown else DS.EditorStyle.pageLean

/**
 * Whether a finger lifted after `held` ms and `travel`, its speed along `speed`, meant the next photo and no aim: a quick
 * run along still at a page's pace (`fling`), short of a press (`most`).
 */
internal fun flicked(travel: Offset, speed: Float, held: Long, fling: Float, most: Long): Boolean =
    held < most && abs(speed) > fling && (speed < 0f) == (travel.x < 0f) && pages(travel.x, travel.y)

/**
 * Whether the neighbour a swipe opened (`next`) gives the stage up: its own preview covers it (the bare plate never
 * does), or its ask is over (landed, refused, unmeasured or overtaken) and no first frame of it is awaited, its picture
 * in if it is the photo open.
 */
internal fun handedOver(develop: Develop, asked: Int?, waiting: Int?, open: Int?, pictured: Boolean, next: Int): Boolean =
    (develop.photo == next && develop.phase == DevelopPhase.PREVIEW) || (asked != next && waiting != next && (open != next || pictured))

/** Whether a photo moved `offset` along of `room`, let go at `speed`, goes to its neighbour (`exists`) or springs back: past `share` or flung. */
internal fun commits(offset: Float, speed: Float, room: Float, fling: Float, exists: Boolean, share: Float = DS.EditorStyle.pageCommit): Boolean {
    if (!exists || offset == 0f) return false
    val flung = abs(speed) > fling && (speed < 0f) == (offset < 0f)
    return abs(offset) > room * share || flung
}

/**
 * The photo paged by the hand at fit, as the Photos app does (owner): it follows the finger, the next one's
 * best picture beside it; past a third or flung, the next opens, else it springs back. The roll's ends give like rubber.
 */
internal class Pager(private val m: RollModel, private val haptics: Grammar) {
    var scope: CoroutineScope? = null
    var glass: Glass? = null
    var reduced = false
    /** The stage's width the photo travels, in the overlay's pixels. */
    var room = 1f
    /** Between two photos as they pass, and the speed that flings, in pixels. */
    var gapPx = 0f
    var flingPx = 0f
    /** How far the photo stands from its place: the overlay draws while it is not zero or a hand-over runs. */
    var shift by mutableFloatStateOf(0f)
        private set
    var from by mutableStateOf<Int?>(null)
        private set
    /** The photo left as the screen showed it, with its edits, copied as the finger came down, and where it lay. */
    var here by mutableStateOf<ImageBitmap?>(null)
        private set
    var hereAt by mutableStateOf<Rect?>(null)
        private set
    private var hereOf: Int? = null
    var alpha by mutableFloatStateOf(1f)
        private set
    private var raw = 0f
    private var ended = false
    private var moving: Job? = null
    /** The photo a release opened, the current one until its open lands. */
    private var opened: Int? = null
    /** The photo a release sent the hand to, while the photos still settle before it is opened. */
    private var committing: Int? = null
    /** Whether a release sent the photo left away: from then its stand-in moves, never the stage. */
    private var gone by mutableStateOf(false)
    /** Whether the photo left was zoomed as its page began: it lies past its room, and its copy is no picture of the whole. */
    var zoomed by mutableStateOf(false)
        private set
    /** Whether a zoomed photo let go now would turn, felt as the finger crosses it. */
    private var turns = false
    /** The last pictures of photos left, as the screen showed them, so going back shows them edited. */
    private val kept = Recent<ImageBitmap>(KEPT)
    private var keptOf: Any? = null

    private fun count(): Int = m.roll?.photos?.size ?: 0
    // Every frame of the roll pages, measured or not: its open says what it is.
    private fun openable(i: Int): Boolean = i in 0 until count()

    /** Whether the roll has a photo beside the one on the stage, the `next` or the one before. */
    fun leads(next: Boolean): Boolean = current()?.let { openable(if (next) it + 1 else it - 1) } == true

    private fun fitted() = atFit(m.zoom?.fitted, m.magnified())

    /** The photo on the stage now: the one asked to open, else the unmeasured one shown, else the one open. */
    private fun current(): Int? = opened ?: m.askedPhoto ?: m.unmeasured ?: m.waiting ?: m.photo?.index?.toInt()

    /** Whether the stage shows the current photo's own render, nothing awaited. */
    private fun landed(at: Int): Boolean =
        opened == null && m.askedPhoto == null && m.waiting == null && m.photo?.index?.toInt() == at && m.pictured()

    /** Whether the stage itself shows the photo left, so it moves with the finger, whatever copy of it is in. */
    fun moves(): Boolean = !gone && from?.let(::landed) == true

    /** How far the stage itself stands from its place: the shift while it shows the photo left, else none. */
    fun stageShift(): Float = if (moves()) shift else 0f

    /** The neighbour the photo moves toward, `raw` its direction. */
    fun toward(): Int? = from?.let { if (raw < 0f || shift < 0f) it + 1 else it - 1 }

    /** What stands for photo `i`: its last picture as shown, else its tile. */
    fun picture(i: Int): ImageBitmap? {
        if (keptOf !== m.roll) return m.tiles[i]
        return kept[i] ?: m.tiles[i]
    }

    /** A finger came down on the photo at fit: the stage as shown copied now, so the drag never waits for it. */
    fun prime() {
        val at = current() ?: return
        if (from != null || !landed(at)) return
        if (keptOf !== m.roll) { kept.clear(); keptOf = m.roll }
        val photo = m.displayed?.photo ?: return
        if (m.pictures) {
            val p = m.picture ?: return
            hold(at, p, photo.rect())
            return
        }
        val v = glass?.view ?: return
        scope?.launch {
            val r = AndroidRect(photo.left.roundToInt(), photo.top.roundToInt(), photo.right.roundToInt(), photo.bottom.roundToInt())
            if (!r.intersect(0, 0, v.width, v.height)) return@launch
            val b = snapshot(v, r, stageSide(v, r.width(), r.height()))?.asImageBitmap() ?: return@launch
            if (current() == at && (from == null || from == at)) hold(at, b, Rect(r.left.toFloat(), r.top.toFloat(), r.right.toFloat(), r.bottom.toFloat()))
        }
    }

    private fun hold(at: Int, b: ImageBitmap, rect: Rect) {
        if (fitted()) kept[at] = b
        here = b
        hereAt = rect
        hereOf = at
    }

    /** A drag along the photo began; during a settle it carries on from where the photos stand. */
    fun begin() {
        // A swipe sent away and still settling goes on to its photo at once, so swipes chain as fast as the hand.
        val sent = committing
        moving?.cancel()
        if (sent != null) send(sent)
        val at = current() ?: return
        val was = from
        if (was != null && was != at) {
            // The open already went to `at`: the shift taken against it, its neighbour now the one left behind. Any
            // other photo (a tile opened from the grid) starts from its own place.
            val gap = room + gapPx
            shift = if (abs(at - was) != 1) 0f else shift + if (at > was) gap else -gap
        }
        if (hereOf != at) { here = null; hereAt = null; hereOf = null }
        from = at
        raw = shift
        zoomed = !fitted()
        turns = false
        alpha = 1f
        ended = false
        gone = false
    }

    /** The finger moved `dx` along. */
    fun drag(dx: Float) {
        if (from == null) return
        raw += dx
        val next = toward() ?: return
        val beyond = !openable(next)
        shift = if (beyond) raw * DS.EditorStyle.pageBand else raw
        if (!beyond && m.tiles[next] == null && m.scrubbing != next) m.scrub(next)
        if (zoomed && !beyond && (abs(raw) > room * DS.EditorStyle.pageCommitZoomed) != turns) {
            turns = !turns
            haptics.tick()
        }
        if (beyond && !ended && abs(raw) > room * DS.EditorStyle.pageEndAt) {
            ended = true
            haptics.edge()
        }
    }

    /** The finger lifted at `speed` px/s along: the next photo opened past its share or flung, where it `flings`, else back to its place. */
    fun release(speed: Float, flings: Boolean = true) {
        val at = from ?: return
        val next = toward()
        val goes = next != null && commits(raw, if (flings) speed else 0f, room, flingPx, openable(next), if (zoomed) DS.EditorStyle.pageCommitZoomed else DS.EditorStyle.pageCommit)
        val sc = scope ?: return reset()
        moving?.cancel()
        committing = if (goes) next else null
        moving = sc.launch {
            val gap = room + gapPx
            val end = if (!goes) 0f else if (raw < 0f) -gap else gap
            if (reduced) shift = end else catchOn(shift, end, speed, DS.EditorStyle.pageRest) { shift = it }
            if (!goes || next == null) return@launch reset()
            // A hand on the tools may have sent it already (`land`).
            if (committing == next) send(next)
            try {
                // The neighbour holds the stage till this ask's own stand-in or frame is laid, or the ask has ended.
                snapshotFlow { handedOver(m.develop, m.askedPhoto, m.waiting, m.photo?.index?.toInt(), m.pictured(), next) }.first { it }
            } finally {
                if (opened == next) opened = null
            }
            if (reduced) alpha = 0f else letGo(DS.Motion.fadeOutMs) { alpha = it }
            if (from == at) reset()
        }
    }

    /**
     * A flick at `speed` told only as it lifted, the photo having stood still under it: it goes as if it had followed;
     * false where nothing pages, zoomed in or on a photo alone.
     */
    fun flick(speed: Float): Boolean {
        if (count() < 2 || m.veiled || !fitted()) return false
        begin()
        drag(sign(speed))
        release(speed)
        return true
    }

    /**
     * The photo left sent away and `next` opened, whole: from then the stage stands still and its stand-in moves. The engine
     * keeps a zoom from one photo to the next, so it ends here.
     */
    private fun send(next: Int) {
        committing = null
        gone = true
        m.scrub(null)
        if (m.zoom?.fitted == false) m.fitView()
        opened = next
        m.open(next)
    }

    /** A hand on the tools: the photo a swipe sent it to is opened at once, its page still sliding in, so what it lays is that one's. */
    fun land() {
        committing?.let(::send)
    }

    /** Whether no hand or settle moves the photos. */
    fun idle(): Boolean = from == null && moving?.isActive != true

    /** The photos set down at once where they were going: a swipe sent away opens its photo, any other comes back. */
    fun settleNow() {
        if (idle()) return
        val sent = committing
        moving?.cancel()
        moving = null
        if (sent != null) send(sent)
        reset()
    }

    /** The gesture cut off: the photo back in its place at once. */
    fun reset() {
        committing = null
        m.scrub(null)
        shift = 0f
        raw = 0f
        from = null
        here = null
        hereAt = null
        hereOf = null
        opened = null
        gone = false
        zoomed = false
        alpha = 1f
    }

    private companion object {
        const val KEPT = 6
    }
}

/** What one hand on the stage is doing, once it is told. */
private enum class Hand { UNTOLD, IDLE, FRAME, PAGE, HOLD, DROP }

/** The photo swiped down at fit, following the finger back into its tile in the roll's grid (owner, r28). */
internal interface Drop {
    /** The swipe taken: false when the photo cannot leave. */
    fun begin(): Boolean
    /** The share of the way down, 0 to 1, and the finger's travel since it touched. */
    fun drag(progress: Float, moved: Offset)
    fun end(toGrid: Boolean)
}

/**
 * The stage's one recogniser, so none steals another's events: two fingers, or one once zoomed, frame the photo, and that
 * one pushed past the photo's edge pages (`slack`, none where it may not); one along at fit pages; held still past the long
 * press shows Before, from any point; a second tap toggles the zoom as it lands.
 */
internal suspend fun PointerInputScope.stageHand(
    pager: Pager,
    compare: Compare,
    zoomed: () -> Boolean,
    pageable: () -> Boolean,
    holdable: () -> Boolean,
    pinch: (Float, Offset, Offset) -> Unit,
    released: (Offset) -> Unit,
    doubleTap: (Offset) -> Unit,
    /** A tap alone so far, which a second one may follow. */
    tapped: () -> Unit,
    shift: () -> Offset,
    drop: Drop? = null,
    owned: () -> Boolean = { false },
    slack: () -> Slack? = { null },
    /** Whether something laid on the photo has taken the finger since it came down: the stage lets it go. */
    lost: () -> Boolean = { false },
) {
    var lastTap = 0L
    var lastAt = Offset.Zero
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        pager.room = size.width.toFloat()
        pager.gapPx = DS.EditorStyle.pageGap.toPx()
        pager.flingPx = DS.EditorStyle.pageFling.toPx()
        // The base's point placed owns the stage: no pan, zoom, hold or drop under it (owner, r32), a flick alone pages.
        if (owned()) {
            if (pageable()) pager.prime()
            return@awaitEachGesture
        }
        // A control over the photo took the finger (the pick's press among them): only two fingers frame then.
        val taken = down.isConsumed
        val slop = viewConfiguration.touchSlop
        val press = viewConfiguration.longPressTimeoutMillis
        compare.slop = slop
        compare.room = DS.CompareStyle.labelRoom.toPx()
        // A second tap soon after the first and near it zooms as it comes down, never as it lifts; only two fingers frame then.
        val near = (down.position - lastAt).getDistance() < viewConfiguration.minimumTouchTargetSize.width.toPx()
        val second = !taken && near && down.uptimeMillis - lastTap < viewConfiguration.doubleTapTimeoutMillis
        if (second) {
            lastTap = 0L
            doubleTap(down.position)
        } else if (!taken && pageable()) pager.prime()
        var hand = if (second) Hand.IDLE else Hand.UNTOLD
        var travel = Offset.Zero
        var along = 0f
        var fallen = 0f
        val paceY = VelocityTracker()
        val reach = size.height * DS.EditorStyle.dropReach
        var panned = Offset.Zero
        var at = down.position
        var now = down.uptimeMillis
        val paceX = VelocityTracker()
        val panPace = VelocityTracker()
        var closed = false
        // One finger alone turns a zoomed photo: a second one laid ends it until all are lifted.
        var brink = if (!second && zoomed()) slack()?.let { Brink(pager, slop, it) } else null
        // At its edge a quick fling may turn it before a copy asked then is in.
        if (brink?.atEdge == true) pager.prime()
        try {
            while (true) {
                val waiting = hand == Hand.UNTOLD && !taken && holdable()
                val event = if (waiting) withTimeoutOrNull((press - (now - down.uptimeMillis)).coerceAtLeast(0L)) { awaitPointerEvent() } else awaitPointerEvent()
                if (hand == Hand.UNTOLD && lost()) {
                    hand = Hand.IDLE
                    continue
                }
                if (event == null) {
                    hand = Hand.HOLD
                    val d = shift()
                    compare.onHeld(at.x + d.x, at.y + d.y)
                    continue
                }
                val c = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull { it.pressed }
                val fingers = event.changes.count { it.pressed }
                if (fingers == 0 || c == null) break
                now = c.uptimeMillis
                at = c.position
                if (fingers > 1) {
                    brink?.release(0f)
                    brink = null
                }
                if (fingers > 1 && hand != Hand.FRAME) {
                    // A second finger: what one finger did ends, the hand frames.
                    if (hand == Hand.PAGE) pager.release(0f)
                    if (hand == Hand.DROP) drop?.end(false)
                    if (hand == Hand.HOLD) compare.onHeldEnd()
                    hand = Hand.FRAME
                }
                when (hand) {
                    Hand.UNTOLD, Hand.IDLE -> {
                        if (hand == Hand.IDLE) continue
                        travel += c.positionChange()
                        if (travel.getDistance() <= slop) continue
                        hand = when {
                            taken -> Hand.IDLE
                            zoomed() -> Hand.FRAME
                            pages(travel.x, travel.y) && pageable() -> Hand.PAGE.also {
                                pager.begin()
                                // The run before the slop counts toward the flick's pace, so a short quick one flings.
                                along = travel.x
                                paceX.addPosition(down.uptimeMillis, Offset.Zero)
                                paceX.addPosition(now, Offset(along, 0f))
                            }
                            travel.y > 0f && pageable() && drop?.begin() == true -> Hand.DROP.also {
                                fallen = travel.y
                                paceY.addPosition(down.uptimeMillis, Offset.Zero)
                                paceY.addPosition(now, Offset(0f, fallen))
                            }
                            else -> Hand.IDLE
                        }
                    }
                    Hand.PAGE -> {
                        val dx = c.positionChange().x
                        along += dx
                        paceX.addPosition(c.uptimeMillis, Offset(along, 0f))
                        pager.drag(dx)
                        c.consume()
                    }
                    Hand.DROP -> {
                        travel += c.positionChange()
                        fallen += c.positionChange().y
                        paceY.addPosition(c.uptimeMillis, Offset(0f, fallen))
                        drop?.drag((fallen / reach).coerceIn(0f, 1f), travel)
                        c.consume()
                    }
                    Hand.HOLD -> {
                        val d = shift()
                        compare.onHeldMove(c.position.x + d.x, c.position.y + d.y)
                        if (compare.splitting) c.consume()
                    }
                    Hand.FRAME -> {
                        val run = event.calculatePan()
                        val zoom = event.calculateZoom()
                        val pan = brink?.let { b -> slack()?.let { b.push(run, it) } } ?: run
                        if (zoom != 1f || pan != Offset.Zero) pinch(zoom, event.calculateCentroid(), pan)
                        panned += run
                        panPace.addPosition(c.uptimeMillis, panned)
                        event.changes.forEach { it.consume() }
                    }
                }
            }
            closed = true
            when (hand) {
                Hand.PAGE -> pager.release(paceX.calculateVelocity().x)
                Hand.DROP -> {
                    // Past a share of the way or flung down it goes; flung back up it stays.
                    val v = paceY.calculateVelocity().y
                    val fling = DS.EditorStyle.pageFling.toPx()
                    drop?.end(v > fling || v > -fling && fallen > reach * DS.EditorStyle.dropCommit)
                }
                Hand.FRAME -> {
                    val v = panPace.calculateVelocity()
                    val turning = brink?.paging == true
                    brink?.release(v.x)
                    released(if (turning) Offset.Zero else Offset(v.x, v.y))
                }
                Hand.HOLD -> compare.onHeldEnd()
                Hand.UNTOLD -> if (!taken) {
                    lastTap = now
                    lastAt = at
                    tapped()
                }
                Hand.IDLE -> Unit
            }
        } finally {
            // A gesture cut off (the phone turned, the editor left) still lets everything come to rest.
            if (!closed) when (hand) {
                Hand.PAGE -> pager.release(0f)
                Hand.DROP -> drop?.end(false)
                Hand.FRAME -> {
                    brink?.release(0f)
                    released(Offset.Zero)
                }
                Hand.HOLD -> compare.cut()
                else -> Unit
            }
        }
    }
}

/** The pager's stage: the photo left and its neighbour side by side in `stage`, over the photo while it moves. */
@Composable
internal fun PagerOverlay(m: RollModel, pager: Pager, modifier: Modifier = Modifier, stage: Rect? = null) {
    val at = pager.from ?: return
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxSize().graphicsLayer { alpha = pager.alpha }) {
        val box = Rect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val room = stage?.takeUnless { it.isEmpty } ?: box
        Box(
            Modifier.matchParentSize().drawBehind {
                val moves = pager.moves()
                // A zoomed photo lies past its room, under the bars: the whole box is its stage until the next one is in.
                val seen = if (pager.zoomed) box else room
                // The stage moving itself shows nowhere past its room.
                if (moves && !pager.zoomed) clipRect(room.left, room.top, room.right, room.bottom, ClipOp.Difference) { drawRect(DS.Colour.ground) }
                clipRect(seen.left, seen.top, seen.right, seen.bottom) {
                    val s = pager.shift
                    val gap = room.width + DS.EditorStyle.pageGap.toPx()
                    // While the stage shows the photo left it moves itself; once sent away, its stand-in moves.
                    if (!moves) {
                        drawRect(DS.Colour.ground, seen.topLeft, seen.size)
                        val here = pager.here
                        if (here != null) picture(here, box, room, s, pager.hereAt) else pager.picture(at)?.let { picture(it, box, room, s, null) }
                    }
                    val next = pager.toward() ?: return@clipRect
                    if (next == at) return@clipRect
                    val dx = s + if (s < 0f) gap else -gap
                    val shown = pager.picture(next)
                    if (shown != null) picture(shown, box, room, dx, null) else numbered(next, room, dx, measurer)
                }
            },
        )
    }
}

/** A finger's touch anywhere here lands the photo a swipe still brings (`Pager.land`), before what lies under it takes it. */
internal fun Modifier.landing(pager: Pager): Modifier = pointerInput(pager) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        pager.land()
    }
}

/** The stage that shows the photo moved with the pager's finger, never seen past its own bounds. */
internal fun Modifier.paged(pager: Pager): Modifier = clipToBounds().shifted(pager)

/** What stands for the photo on the stage (a still, the develop-in's plate) moved with it, in step. */
internal fun Modifier.shifted(pager: Pager): Modifier = graphicsLayer { translationX = pager.stageShift() }

/** A frame with nothing read yet: the ground with its number, moved `dx` along. */
private fun DrawScope.numbered(i: Int, room: Rect, dx: Float, measurer: TextMeasurer) {
    drawRect(DS.Colour.ground, Offset(room.left + dx, room.top), room.size)
    val text = measurer.measure((i + 1).toString(), DS.Type.title.copy(color = DS.Colour.ink2))
    drawText(text, topLeft = Offset(room.center.x + dx - text.size.width / 2f, room.center.y - text.size.height / 2f))
}

/** `b` fitted whole in `room`, or laid on `on`, moved `dx` along. */
private fun DrawScope.picture(b: ImageBitmap, box: Rect, room: Rect, dx: Float, on: Rect?) {
    val at = on ?: lay(null, Size(b.width.toFloat(), b.height.toFloat()), box, room)?.photo ?: return
    drawImage(
        b,
        dstOffset = IntOffset((at.left + dx).roundToInt(), at.top.roundToInt()),
        dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()),
    )
}
