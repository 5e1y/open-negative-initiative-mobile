package fr.courtillon.onimobile.ui

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.CloseDisc
import fr.courtillon.onimobile.ds.ContactStyle
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Fold
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.RunWords
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.capped
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.rememberPocketArt
import fr.courtillon.onimobile.ds.safeBottom
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.steadyTop
import fr.courtillon.onimobile.ds.windowWidth
import fr.courtillon.onimobile.roll.Cause
import fr.courtillon.onimobile.roll.Ending
import fr.courtillon.onimobile.roll.ExportChoice
import fr.courtillon.onimobile.roll.ExportMark
import fr.courtillon.onimobile.roll.ExportPhase
import fr.courtillon.onimobile.roll.ExportSession
import fr.courtillon.onimobile.roll.Exports
import fr.courtillon.onimobile.roll.How
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Writes
import fr.courtillon.onimobile.roll.plan
import fr.courtillon.onimobile.roll.scope
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import uniffi.oni_mobile_ffi.Stage

/**
 * Export (owner, 2026-12-22): the open photo steps back into its roll's contact sheet over the roll's own pocket, open and
 * empty; the choices and one key under it. The key, or the sheet pulled down to the pocket, sets the photos going, each as
 * its file is written; the words say which and what is done to it. It closes in every phase: an export runs on behind it.
 */
@Composable
internal fun ExportRoom(m: RollModel, shown: Boolean, live: Boolean, side: Boolean, sharp: suspend () -> ImageBitmap?, from: () -> Rect?, closed: () -> Unit) {
    val session = m.export
    val open = m.photo?.index?.toInt() ?: 0
    val reduced = reducedMotion()
    val scene = remember(session, open, reduced) { ExportScene((session.exportable() + open).distinct().sorted(), open, reduced) }
    val was = remember(scene) { mutableStateOf(false) }
    val still = LocalInspectionMode.current
    // The roll's pocket is made once the editor has settled, so the export opens at the touch.
    var ahead by remember(m.folder) { mutableStateOf(false) }
    LaunchedEffect(m.folder) {
        delay(ContactStyle.aheadMs)
        ahead = true
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val window = with(LocalDensity.current) { IntSize(constraints.maxWidth - if (side) ContactStyle.side.roundToPx() else 0, constraints.maxHeight) }
        val cast = if (ahead || shown || was.value) pocketOf(m, (window.width * ContactStyle.pocket).roundToInt()) else null
        // Composed only while it shows or still leaves.
        if (!shown && (!was.value || scene.gone)) {
            SideEffect {
                // An export seen through to its end is told once: the next time, the choices.
                if (was.value && session.phase is ExportPhase.Done) session.reconsider()
                was.value = false
            }
            return@BoxWithConstraints
        }
        SideEffect { was.value = true }
        LaunchedEffect(session, shown) {
            if (!shown) return@LaunchedEffect
            // The open photo's whole decode starts at once, while the choices are read, and both are weighed.
            m.readyExport()
            m.weigh()
        }
        val now = told(m, session)
        // From its grid, a roll written whole is done with: closed, its pocket goes back to its place on Home.
        val home = LocalHomeward.current
        val root = remember { arrayOf(Offset.Zero) }
        val leave = {
            val shuts = scene.shut && now.at == At.DONE && m.grid && !reduced && now.ending?.lone != true
            val shelved = shuts && home != null && m.folder?.let { p -> scene.handOver()?.let { (cast, pose) -> home.shelve(p, cast, pose.copy(foot = pose.foot + root[0])) } } != null
            if (shelved) m.home() else closed()
        }
        BackHandler(shown && live) { leave() }
        follow(m, session, scene, now)
        val title = stringResource(R.string.export_title)
        val most = maxHeight * ContactStyle.keysMost
        // A shot takes one frame: all of it is there at once.
        val seen = Modifier.graphicsLayer { alpha = if (still) 1f else scene.share }
        val opening = LocalExportOpening.current.asked
        val sharing = remember { Sharing(opening) }
        val keys = @Composable {
            Column(seen.verticalScroll(rememberScrollState())) { Handover(now.at, align = Alignment.BottomCenter) { Keys(m, session, scene, it, now, sharing) } }
        }
        Box(Modifier.fillMaxSize().onGloballyPositioned { root[0] = it.positionInRoot() }.pointerInput(Unit) {}.semantics { paneTitle = title; isTraversalGroup = true }) {
            if (side) Row(Modifier.fillMaxSize()) {
                Laid(m, session, scene, cast, shown, now, sharp, from, window, { null }, Modifier.weight(1f).fillMaxHeight())
                Box(Modifier.width(ContactStyle.side).fillMaxHeight().ground(scene).safeVertical().clearsCutout().padding(end = DS.Rhythm.gutterWide), contentAlignment = Alignment.Center) { keys() }
            } else {
                var tall by remember(window) { mutableIntStateOf(0) }
                Laid(m, session, scene, cast, shown, now, sharp, from, window, { tall }, Modifier.fillMaxSize())
                // The keys keep the height of the tallest they have been: the pocket stands on them and never moves for a word.
                Box(
                    Modifier.align(Alignment.BottomCenter).capped(windowWidth(), DS.EditorStyle.sheetMost).onSizeChanged { tall = max(tall, it.height) }
                        .heightIn(min = with(LocalDensity.current) { tall.toDp() }, max = most).safeBottom().padding(horizontal = DS.Rhythm.gutterWide).padding(bottom = DS.Rhythm.keyFoot),
                    contentAlignment = Alignment.BottomCenter,
                ) { keys() }
            }
            CloseDisc(Modifier.align(Alignment.TopStart).clearsCutout().padding(start = DS.StepHeadStyle.keyEdge, top = steadyTop() + DS.StepHeadStyle.loneTop).then(seen), disc = DS.StepHeadStyle.disc) { leave() }
            ShareMenu(m, sharing)
        }
    }
}

/** The roll's own pocket `wide` pixels across, as its scene draws it; none until it is made. */
@Composable
private fun pocketOf(m: RollModel, wide: Int): PocketCast? {
    val path = m.folder
    if (wide <= 0 || path == null) return null
    val density = LocalDensity.current
    val pocket = rollPocket(m, path, with(density) { wide.toDp() })
    val art = rememberPocketArt(pocket.recipe(wide, density.fontScale))
    // It comes in its film's colours with its sticker on, unless they are not there within a wait's grace.
    var graced by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path) { delay(DS.Motion.waitMs); graced = true }
    val whole = pocket.film == null || pocket.sticker != null || graced
    return remember(art, pocket.sticker, whole) { art?.takeIf { whole }?.let { PocketCast(it, pocket.sticker, wide.toFloat()) } }
}

/** What the keys under the pocket are for: the choices, the run, or one of its ends. */
private enum class At { CHOICES, RUNNING, HALTED, DONE }

/** Where the export stands: its run under way, else how the last one ended where that is still to be said. */
private class Now(val at: At, val running: ExportPhase.Running?, val ending: Ending?) {
    /** The photos it writes, or wrote, or was to write; none said by the choices. */
    val asked: List<Int>? get() = running?.which ?: ending?.asked

    /** Those of them whose file is written. */
    fun written(session: ExportSession): List<Int> = when {
        running != null -> running.which.filter { session.marks.getOrNull(it) == ExportMark.WRITTEN }
        ending != null -> ending.asked.filter { it in ending.written }
        else -> emptyList()
    }
}

@Composable
private fun told(m: RollModel, session: ExportSession): Now {
    val phase = session.phase
    // A lone photo's end is told where it was seen written, never again as the export opens on the next.
    var seen by rememberSaveable { mutableStateOf(false) }
    if (phase is ExportPhase.Running) SideEffect { seen = true }
    // An end is told by its ending, the model's once read, else the session's.
    val ending = (m.ending?.takeIf { phase.ended || phase is ExportPhase.Idle && !session.again } ?: phase.ending(session))?.takeIf { seen || !it.lone }
    return when {
        phase is ExportPhase.Running -> Now(At.RUNNING, phase, null)
        ending == null -> Now(At.CHOICES, null, null)
        ending.how == How.DONE -> Now(At.DONE, null, ending)
        else -> Now(At.HALTED, null, ending)
    }
}

/** Whether an export's phase is one of its ends. */
private val ExportPhase.ended: Boolean get() = this is ExportPhase.Done || this is ExportPhase.Stopped || this is ExportPhase.Failed

/** The session's end as the screen tells it, before the model has read the marks again; none while not ended. */
private fun ExportPhase.ending(session: ExportSession): Ending? {
    val e = when (this) {
        is ExportPhase.Done -> exported
        is ExportPhase.Stopped -> exported
        is ExportPhase.Failed -> exported
        else -> return null
    }
    val last = session.last ?: session.choice
    val asked = if (last.writes != Writes.PHOTO) session.exportable() else e.photos.map { it.toInt() }
    return Ending.of(asked, last.jpeg, e, last.writes == Writes.SHEET)
}

/** The scene told what the export does: as it stands when the screen opens on it, then each photo as its file lands. */
@Composable
private fun follow(m: RollModel, session: ExportSession, scene: ExportScene, now: Now) {
    val said by rememberUpdatedState(now)
    LaunchedEffect(scene) {
        var first = true
        var was: Now? = null
        snapshotFlow { said to scene.laid }.filter { it.second }.map { it.first }.collectLatest { n ->
            val run = n.running
            val last = was
            was = n
            when {
                run != null -> {
                    if (last?.running?.which !== run.which) scene.begin(run.which.size)
                    val written = n.written(session)
                    if (first) scene.put(written) else written.forEach(scene::written)
                }
                n.ending != null -> {
                    val written = n.written(session)
                    if (!first) written.forEach(scene::written)
                    if (n.at == At.DONE) scene.finish()
                    if (first) scene.put(written)
                }
                last?.ending != null -> scene.again()
            }
            first = false
        }
    }
}

/** The sheet and the pocket, drawn in one canvas; `keys` is the height of what stands under them, none beside them. */
@Composable
private fun Laid(m: RollModel, session: ExportSession, scene: ExportScene, cast: PocketCast?, shown: Boolean, now: Now, sharp: suspend () -> ImageBitmap?, from: () -> Rect?, window: IntSize, keys: () -> Int?, modifier: Modifier) {
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val top = WindowInsets.safeDrawing.getTop(density)
    val bottom = WindowInsets.safeDrawing.getBottom(density)
    val still = LocalInspectionMode.current
    val open = m.photo?.index?.toInt()
    val measurer = rememberTextMeasurer()
    var large by remember { mutableStateOf<Pair<Int, ImageBitmap>?>(null) }
    val going = now.asked ?: part(m, session) ?: if (session.roll) session.exportable() else listOfNotNull(open)
    val roll = if (now.asked == null) session.roll else now.asked != listOf(open)
    val stand = keys()
    val lay = lay@{ keys: Int? ->
        if (cast == null || keys == 0) return@lay
        with(density) {
            val foot = window.height - (keys ?: bottom) - ContactStyle.foot(window.height.toDp()).toPx()
            scene.lay(cast, Size(window.width.toFloat(), window.height.toFloat()), top + ContactStyle.top.toPx(), foot, density, { i -> large?.takeIf { it.first == i }?.second ?: m.standIn(i) }, { it.inks(scene.photos.map { i -> i + 1 }, density, measurer) }) { i ->
                m.tiles[i]?.let { it.width.toFloat() / it.height } ?: m.aspects.getOrNull(i) ?: ContactStyle.aspect
            }
        }
        scene.choose(roll || scene.photos.size == 1, now.ending?.sheet ?: session.sheet, going.toHashSet()::contains)
        if (still) {
            scene.show(true)
            if (now.at == At.DONE) scene.finish()
            now.running?.let { scene.begin(it.which.size) }
            scene.put(now.written(session))
            scene.settle()
        }
    }
    SideEffect { lay(stand) }
    LaunchedEffect(scene, shown) {
        // It leaves the editor on the picture the editor shows: its tile, drawn this wide, is a blur.
        if (shown) large = sharp()?.let { scene.open to it }
        scene.show(shown)
    }
    LaunchedEffect(scene) {
        while (true) {
            // The clock runs only while something moves.
            snapshotFlow { scene.moving }.first { it }
            var then = withFrameNanos { it }
            var inside = scene.stowed
            var closed = scene.shut
            while (scene.moving) {
                val at = withFrameNanos { it }
                scene.step((at - then) / 1e9f)
                then = at
                if (scene.stowed > inside) haptics.tick()
                if (scene.shut && !closed) haptics.done()
                inside = scene.stowed
                closed = scene.shut
            }
        }
    }
    val start = starts(m, session)
    val pulls by rememberUpdatedState(start.takeIf { now.at == At.CHOICES && shown })
    Box(
        modifier
            .onGloballyPositioned {
                scene.from = from()?.translate(-it.positionInWindow())
                // The keys have their height by now: the pocket stands on them from the first frame drawn.
                lay(keys())
            }
            .pointerInput(scene) {
                var down = 0f
                detectVerticalDragGestures(
                    onDragStart = { down = 0f },
                    onDragEnd = { if (scene.letGo()) pulls?.let { go -> haptics.commit(); go() } },
                    onDragCancel = { scene.letGo() },
                ) { change, by ->
                    if (pulls == null) return@detectVerticalDragGestures
                    change.consume()
                    down += by
                    scene.pulled(down, this)
                }
            }
            .drawBehind { scene.run { draw() } },
    )
}

/** The ground of what stands beside the sheet, coming as it does. */
private fun Modifier.ground(scene: ExportScene) = drawBehind { drawRect(DS.Colour.ground, alpha = scene.share) }

/** What stands under the pocket, one group of words and keys for each moment of the export. */
@Composable
private fun Keys(m: RollModel, session: ExportSession, scene: ExportScene, at: At, now: Now, sharing: Sharing) {
    // Handed over, the last moment's keys keep what they said while they leave.
    val kept = remember { mutableStateOf(now) }
    if (now.at == at) SideEffect { kept.value = now }
    val n = if (now.at == at) now else kept.value
    var details by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(DS.Rhythm.label), Alignment.CenterHorizontally) {
        when (at) {
            At.CHOICES -> Choices(m, session)
            At.RUNNING -> n.running?.let {
                Doing(session, it, m.exportedBefore)
                StopKey(session)
            }
            At.HALTED -> n.ending?.let { e ->
                Halted(m, e, titled = e.how == How.STOPPED) { details = true }
                EndingKeys(m, e, sharing) { session.reconsider() }
                if (details) EndingDetails(m, e) { details = false }
            }
            // Nothing is offered while the pocket shuts: its keys come once it holds every photo.
            At.DONE -> n.ending?.let { e -> Appear(scene.shut || LocalInspectionMode.current) { Exported(m, e, sharing) } }
        }
    }
}

/** The part of the roll the key writes, its photos changed since; none when it writes all of what is chosen. */
private fun part(m: RollModel, session: ExportSession): List<Int>? =
    plan(m.marks, m.flat, m.photo?.index?.toInt(), session.roll, session.jpeg).takeIf { session.roll && !session.sheet && it.partial }?.which

/** What starts the export the choices ask for; null while it cannot: another one runs, or the phone lacks the room. */
@Composable
private fun starts(m: RollModel, session: ExportSession): (() -> Unit)? {
    val open = m.photo?.index?.toInt()
    val ask = notifyAsk()
    // One export at a time, of any roll; and none the phone has no room for, which waits for another choice.
    if (Exports.running || lacksRoom(m.weight(session), m.free)) return null
    return {
        val which = part(m, session)
        if (session.roll) ask { session.start(open, which) } else session.start(open, which)
    }
}

/**
 * What the export writes: this photo, the whole roll or its contact sheet (only when the roll has more than one), JPEG or
 * TIFF, on one line where it is wide enough for their words, both remembered for the roll; over them only what the hand must know; the one key says how many and about what weight.
 */
@Composable
private fun Choices(m: RollModel, session: ExportSession) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val exportable = session.exportable()
    val open = m.photo?.index?.toInt()
    val asked = if (session.roll) exportable else listOfNotNull(open)
    val waiting = session.awaiting.filter { it in asked }
    val p = plan(m.marks, m.flat, open, session.roll, session.jpeg)
    val changed = session.roll && !session.sheet && p.partial
    Hindrance(m, session)
    // Never a bar to the export: the note and the way to the photos, which the export does not wait for.
    Fold(waiting.isNotEmpty()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arranged.inline, verticalAlignment = Alignment.CenterVertically) {
            val k = waiting.size
            Label(pluralStringResource(R.plurals.export_awaiting, k, k), Modifier.weight(1f), tone = Tone.INK2, wrap = true)
            TextKey(stringResource(if (k > 1) R.string.export_show_first else R.string.export_show_photo)) {
                val first = waiting.firstOrNull() ?: return@TextKey
                haptics.tick()
                m.exportShown = false
                m.pickBase(first)
            }
        }
    }
    // Only the photos changed are offered once the roll holds its files: the whole roll again is the quiet choice.
    if (changed) {
        val ask = notifyAsk()
        TextKey(stringResource(R.string.export_all_again, p.all), enabled = !Exports.running) { ask { session.start(open, scope(m.marks, m.flat, open, true)) } }
    }
    val writes = listOf(stringResource(R.string.export_photo), stringResource(R.string.export_roll), stringResource(R.string.export_sheet))
    val several = exportable.size > 1
    val scopes = @Composable { modifier: Modifier -> if (several) Tabs(writes, session.writes.ordinal, modifier) { session.writes = Writes.entries[it] } }
    // A contact sheet is a JPEG: the format rests on it, and the roll's own is back with its photos.
    val formats = @Composable { modifier: Modifier -> Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), if (session.choice.jpeg) 0 else 1, modifier, enabled = !session.sheet) { session.jpeg = it == 0 } }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (several && maxWidth < ContactStyle.abreast * LocalDensity.current.fontScale) Column(verticalArrangement = Arranged.keys) {
            scopes(Modifier)
            formats(Modifier)
        } else Row(horizontalArrangement = Arranged.keys) {
            scopes(Modifier.weight(writes.size.toFloat()))
            formats(Modifier.weight(FORMATS))
        }
    }
    val start = starts(m, session)
    val count = exportable.size
    val words = when {
        changed -> pluralStringResource(R.plurals.export_changed, p.changed, p.changed)
        session.again && session.last == session.choice -> stringResource(R.string.export_again)
        session.sheet -> stringResource(R.string.export_sheet_one)
        !session.roll -> stringResource(R.string.export_one)
        else -> pluralStringResource(R.plurals.export_n, count, count)
    }
    // The weight read is the whole scope's: a part of it is not weighed.
    val weighs = m.weight(session)?.takeIf { !changed }?.let { bytes -> weightText(bytes, { Formatter.formatShortFileSize(context, it) }, stringResource(R.string.export_about)) }
    Button(listOfNotNull(words, weighs).joinToString(SEPARATOR), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT, enabled = start != null) { start?.invoke() }
}

/** Why the export cannot start, in `ink`, and the way on: another roll's under way, or the phone short of room. */
@Composable
private fun Hindrance(m: RollModel, session: ExportSession) {
    val context = LocalContext.current
    val format = { bytes: Long -> Formatter.formatShortFileSize(context, bytes) }
    val bytes = m.weight(session)
    val free = m.free
    val other = Exports.job?.takeIf { it.running && it.folder != m.folder }
    if (other != null) return Label(stringResource(R.string.export_busy, other.roll, other.progress?.done?.toInt() ?: 0, other.total), Modifier.fillMaxWidth(), wrap = true)
    if (!lacksRoom(bytes, free) || bytes == null || free == null) return
    Label(stringResource(R.string.export_no_room, sizeText(significant(bytes), format), sizeText(free, format)), Modifier.fillMaxWidth(), wrap = true)
    // The way to free some, and what JPEG would weigh where TIFF is chosen.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arranged.inline, verticalAlignment = Alignment.CenterVertically) {
        val small = if (!session.jpeg) m.weight(session.roll, true) else null
        val about = stringResource(R.string.export_about)
        if (small != null) Label(stringResource(R.string.export_jpeg_instead, weightText(small, format, about)), Modifier.weight(1f), tone = Tone.INK2, wrap = true)
        else Spacer(Modifier.weight(1f))
        causeWords(Cause.ROOM)?.let { c -> TextKey(c.way.orEmpty()) { c.go?.invoke() } }
    }
}

/** The engine's own steps through a photo, in order, as the hand reads them. */
@Composable
private fun steps(choice: ExportChoice): List<Pair<Stage, String>> = listOfNotNull(
    Stage.DECODING to stringResource(R.string.step_reading),
    // A contact sheet's tiles are read at half size, which needs none.
    if (choice.writes == Writes.SHEET) null else Stage.DEMOSAICING to stringResource(R.string.step_demosaicing),
    Stage.RENDERING to stringResource(R.string.step_rendering),
    Stage.ENCODING to stringResource(if (choice.jpeg) R.string.step_jpeg else R.string.step_tiff),
    Stage.WRITING to stringResource(R.string.step_writing),
)

/** The run on one line: the photo in hand out of all asked, `before` of them written by the runs this one resumes, and its step. */
@Composable
private fun Doing(session: ExportSession, p: ExportPhase.Running, before: Int) {
    val steps = steps(session.last ?: session.choice)
    val at = steps.indexOfFirst { it.first == p.stage }.coerceAtLeast(0)
    val total = before + p.which.size
    val done = before + p.done
    RunWords(
        if (total > 1) stringResource(R.string.export_at, min(done + 1, total), total) else null,
        steps.map { it.second }, at, (done + at.toFloat() / steps.size) / total,
        // Its own air over the key: the line is read, never pressed.
        Modifier.padding(bottom = DS.Space.sm),
    )
}

/** The two formats' share of the line, beside the scopes'. */
private const val FORMATS = 2f

/** The dot the voice sets between two facts of a line. */
private const val SEPARATOR = " · "

/** While a run writes, its Stop: a neutral key, the files written kept. */
@Composable
private fun StopKey(session: ExportSession) {
    // Stop takes effect once the photo in hand is written: the key says it is stopping until then.
    val stopping = stringResource(R.string.stopping).takeIf { session.stopWanted }
    Button(stringResource(R.string.stop), Modifier.fillMaxWidth(), kind = ButtonKind.NEUTRAL, enabled = stopping == null, working = stopping) { session.stop() }
}
