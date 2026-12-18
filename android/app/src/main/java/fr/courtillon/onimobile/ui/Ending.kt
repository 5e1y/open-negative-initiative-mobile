package fr.courtillon.onimobile.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import android.text.format.Formatter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Details
import fr.courtillon.onimobile.ds.EqualKeys
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Overlay
import fr.courtillon.onimobile.ds.Sheet
import fr.courtillon.onimobile.ds.SheetKind
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.Exports
import fr.courtillon.onimobile.roll.Ending
import fr.courtillon.onimobile.roll.How
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Cause
import fr.courtillon.onimobile.roll.causeOf
import fr.courtillon.onimobile.roll.shortfall
import fr.courtillon.onimobile.roll.currentIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** A lone photo written: told by a notice, never by the sheet. */
internal val Ending.lone: Boolean get() = how == How.DONE && asked.size == 1

/**
 * An export's end in its sheet (direction §3.7, §4.15). Done: the roll's pile, "Rouleau exporté", one grey line.
 * Stopped or failed: what happened, what is kept and where, a Details key opening their sheet.
 */
@Composable
internal fun EndingBlock(m: RollModel, e: Ending, side: Boolean, titled: Boolean = false, short: Boolean = false, details: () -> Unit = {}) {
    if (e.how == How.DONE) Developed(m, e, side, short) else Halted(m, e, titled, details)
}

/**
 * The roll exported: its pile of the photos written as the hero, the done disc on its top print's corner, the outcome
 * under it, centred; on its side the pile smaller, gone first from a sheet too `short` for it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Developed(m: RollModel, e: Ending, side: Boolean, cramped: Boolean) {
    val st = DS.ExportStyle
    // On a short screen, or a side sheet measured short, the pile gives way, never the words.
    val short = if (side) cramped else LocalConfiguration.current.screenHeightDp.dp < st.heroRoom
    // The prints its Home object shows, else the strip's tiles of the photos written.
    val covered = m.folder?.let { cover(m, it) }.orEmpty()
    val prints = covered.ifEmpty { e.asked.filter { it in e.written }.take(st.prints).mapNotNull { m.tiles[it] } }.take(4)
    val width = if (side) st.heroSide else st.hero
    val pile = @Composable {
        val shown = prints.map { PilePrint.Photo(it, false) }.ifEmpty { listOf(PilePrint.Drawn) }
        RollPile(shown, m.folder.hashCode(), m.stock, m.film, developed = true, Modifier.width(width).clearAndSetSemantics {}) { laid ->
            // The done disc centred on the top print's top-right corner, as it leans, pushed out by its overhang.
            val top = laid.prints.first()
            val turn = Math.toRadians(top.lean.toDouble())
            val (hx, hy) = top.rect.width / 2 to -top.rect.height / 2
            val corner = top.rect.center + Offset((hx * cos(turn) - hy * sin(turn)).toFloat(), (hx * sin(turn) + hy * cos(turn)).toFloat())
            val half = with(LocalDensity.current) { (st.done / 2).toPx() }
            val out = with(LocalDensity.current) { st.doneOut.toPx() }
            DoneBadge(Modifier.offset { IntOffset((corner.x - half + out).roundToInt(), (corner.y - half - out).roundToInt()) })
        }
    }
    val words = @Composable { centred: Boolean ->
        Label(head(e, m), role = TextRole.TITLE, centred = centred, wrap = true)
        Label(line(e), Modifier.padding(top = DS.Rhythm.under), tone = Tone.INK2, centred = centred, wrap = true)
        if (m.folder?.let { e.elsewhere(it) } == true) {
            Label(stringResource(R.string.elsewhere_note), Modifier.padding(top = DS.Rhythm.under), tone = Tone.INK2, centred = centred, wrap = true)
        }
        // The one photo passed over gets its two ways back: once more alone, or opened to see why.
        val passed = e.skipped.singleOrNull()
        // Each key kept on one line; when the two do not fit side by side they stack, centred.
        if (passed != null && e.how == How.DONE) FlowRow(horizontalArrangement = Arrangement.spacedBy(DS.Space.s, Alignment.CenterHorizontally)) {
            TextKey(stringResource(R.string.retry_photo), enabled = !Exports.running) { m.retrySkipped(passed) }
            TextKey(stringResource(R.string.skipped_edit, passed + 1)) {
                m.exportShown = false
                m.open(passed)
            }
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!short) {
            pile()
            Spacer(Modifier.height(DS.Rhythm.content))
        }
        words(true)
    }
}

/** Done, on the pile: an `ink` disc holding the check in the ground's black, ringed in the sheet's grey. */
@Composable
private fun DoneBadge(modifier: Modifier) {
    val st = DS.ExportStyle
    Box(
        modifier.size(st.done).background(DS.Colour.surface, CircleShape).padding(st.doneRing).background(DS.Colour.ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.check, Modifier.size(st.doneGlyph), DS.Colour.ground) }
}

/** An export stopped or refused: what happened, what is kept and where; the rest in the details sheet. */
@Composable
private fun Halted(m: RollModel, e: Ending, titled: Boolean, details: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (!titled) Label(head(e, m), Modifier.padding(bottom = DS.Rhythm.under), role = TextRole.TITLE, wrap = true)
        Label(kept(e), tone = Tone.INK2, wrap = true)
        // The key's words on the text's own edge: its face pulled back by its inner padding.
        if (e.reason != null || times(e) != null) TextKey(stringResource(R.string.details), Modifier.padding(top = DS.Space.s).offset(x = -DS.Rhythm.rowText), clicked = details)
    }
}

/**
 * An end's details in a docked sheet over the export: the summary in the person's words first, the engine's own text
 * folded under "Texte technique", then Copier and Partager le journal.
 */
@Composable
internal fun EndingDetails(m: RollModel, e: Ending, dismissed: () -> Unit) {
    val title = stringResource(R.string.ending_details_title)
    Overlay(true, title, dismissed) {
        Sheet(title, Modifier.fillMaxWidth(), kind = SheetKind.DOCKED, closed = dismissed) { EndingFacts(m, e) }
    }
}

@Composable
private fun EndingFacts(m: RollModel, e: Ending) {
    val context = LocalContext.current
    val times = times(e)
    val short = shortfall(e.reason)?.let { Formatter.formatShortFileSize(context, it) }
    val step = stringResource(R.string.export)
    val log = logText(step, "", "", e.reason.orEmpty(), versionOf(context))
    val copied = stringResource(R.string.log_copied)
    Column(Modifier.fillMaxWidth()) {
        Label(head(e, m), emphasis = true, wrap = true)
        Label(kept(e), Modifier.padding(top = DS.Rhythm.under), tone = Tone.INK2, wrap = true)
        if (short != null) Label(pluralStringResource(R.plurals.ending_short, e.written.size, short, e.written.size, e.asked.size), Modifier.padding(top = DS.Space.s), tone = Tone.INK2, wrap = true)
        if (times != null) Label(times, Modifier.padding(top = DS.Space.s), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
        if (e.reason != null) Details(e.reason.orEmpty(), Modifier.padding(top = DS.Space.s), label = stringResource(R.string.ending_technical))
        if (e.reason != null) FootKeys(Modifier.padding(top = DS.Space.s)) {
            TextKey(stringResource(R.string.copy_log), it) {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(step, log))
                m.tell(copied)
            }
            TextKey(stringResource(R.string.share_log), it, icon = Icons.share) { shareLog(context, step, log) }
        }
        if (e.reason != null) Label(stringResource(R.string.log_privacy), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
    }
}

/** What happened, in the person's words: "Roll exported" for a whole roll, else how it ended. */
@Composable
internal fun head(e: Ending, m: RollModel): String {
    val at = e.failedAt
    return when (e.how) {
        How.DONE -> stringResource(if (e.whole) R.string.ending_roll else R.string.ending_finished)
        How.STOPPED -> stringResource(R.string.ending_stopped)
        How.FAILED -> causeWords(causeOf(e.reason))?.head ?: when {
            at == null -> stringResource(if (m.readOnly != null) R.string.ending_read_only else R.string.ending_failed_folder)
            e.asked.size == 1 -> stringResource(R.string.ending_failed_this)
            else -> stringResource(R.string.ending_failed_photo, e.position(at))
        }
    }
}

/** The files' total size, summed off the main thread: a roll's files are dozens of disk reads. */
@Composable
private fun size(e: Ending): String? {
    val context = LocalContext.current
    val bytes by produceState<Long?>(null, e) { value = withContext(Dispatchers.IO) { e.written.values.sumOf { File(it).length() } } }
    return bytes?.takeIf { it > 0 }?.let { sizeText(it) { b -> Formatter.formatShortFileSize(context, b) } }
}

/** A roll done in one grey line: how many photos, their size, any passed over. */
@Composable
private fun line(e: Ending): String {
    val n = e.written.size
    // One photo passed over is named; several are counted.
    val skipped = e.skipped.singleOrNull()?.let { stringResource(R.string.skipped_photo, it + 1) }
        ?: e.skipped.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.skipped, it, it) }
    return listOfNotNull(pluralStringResource(R.plurals.photos, n, n), size(e), skipped).joinToString(SEPARATOR)
}

/** What a stop or a failure kept, and where; or that nothing moved. */
@Composable
private fun kept(e: Ending): String {
    val n = e.written.size
    if (n == 0) return stringResource(R.string.ending_nothing)
    return pluralStringResource(R.plurals.ending_kept, n, n, e.asked.size, leaf(e.folder))
}

/** The time the export took and each stage's share of it, for the desktop's next speed-up; none untimed. */
@Composable
private fun times(e: Ending): String? {
    val s = e.seconds.map { decimal(it, 1) }
    return if (s.size == 4) stringResource(R.string.export_times, duration(e.total), s[0], s[1], s[2], s[3]) else null
}

/** The dot the voice sets between two facts of a line. */
private const val SEPARATOR = " · "

/** Which of a done ending's keys: all of them, the two pinned at a side sheet's foot, or the quiet rest under its words. */
internal enum class EndKeys { ALL, MAIN, REST }

/**
 * The ending's keys at the sheet's foot, one primary key first.
 * Done: Partager the one blue. Stopped or failed: the way on as the one blue, one secondary beside it, and
 * Voir · Partager · Changer de format behind "Plus".
 */
@Composable
internal fun EndingKeys(m: RollModel, e: Ending, keys: EndKeys = EndKeys.ALL, again: () -> Unit) {
    val n = e.written.size
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gone = stringResource(R.string.files_gone)
    val unlent = stringResource(R.string.cannot_lend)
    val files = e.asked.mapNotNull { e.written[it] }
    val view = { lend(scope, context, m, files.take(1), gone, unlent, all = false) }
    if (e.how == How.DONE) {
        val under = if (keys == EndKeys.REST) Modifier.padding(top = DS.Rhythm.content) else Modifier
        Column(Modifier.fillMaxWidth().then(under), horizontalAlignment = Alignment.CenterHorizontally) {
            if (keys != EndKeys.REST) {
                ShareKey(m, files, ButtonKind.ACCENT, Modifier.fillMaxWidth())
                Button(stringResource(R.string.view), Modifier.fillMaxWidth().padding(top = DS.Rhythm.keys), kind = ButtonKind.NEUTRAL) { view() }
            }
            if (keys == EndKeys.MAIN) return@Column
            // Where the files land, in the person's words; the gallery lists them once scanned (Exports.ended).
            val inRoll = m.folder?.let { e.elsewhere(it) } != true
            val where = if (inRoll) stringResource(R.string.ending_where_roll, e.folder.trimEnd('/').substringAfterLast('/')) else stringResource(R.string.ending_where_pictures)
            Label(where, Modifier.padding(top = DS.Space.s), role = TextRole.CAPTION, tone = Tone.INK2, centred = true, wrap = true)
            // Starting over is the quiet way, a text key under the two.
            TextKey(stringResource(R.string.export_change), Modifier.padding(top = DS.Space.s)) { again() }
            Details("", Modifier.padding(top = DS.Space.s)) {
                Column(Modifier.fillMaxWidth()) {
                    FolderRow(m, e.folder)
                    times(e)?.let { Label(it, role = TextRole.CAPTION, tone = Tone.INK2, wrap = true) }
                }
            }
        }
        return
    }
    if (keys == EndKeys.REST) return
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val left = e.left { m.marks.getOrNull(it)?.currentIn(e.jpeg) == true }.size
        val at = e.failedAt
        // A read-only roll with nothing written has no next step until such exports go elsewhere: the choices alone.
        val readOnly = causeOf(e.reason) == Cause.READ_ONLY
        val commits = left > 0 && !readOnly && !(m.readOnly != null && n == 0)
        // A cause with a way of its own (room to free, access to give) takes the blue; resuming waits beside it.
        val cause = causeWords(causeOf(e.reason))?.takeIf { it.way != null }
        EqualKeys {
            // The folder takes no write: the rest goes to the phone's pictures, as a read-only roll's exports do.
            if (readOnly && left > 0) Button(stringResource(R.string.export_to_pictures), Modifier.fillMaxWidth(), icon = Icons.export, kind = ButtonKind.ACCENT) {
                if (m.readOnly == null) m.readOnly = e.reason
                m.resume()
            }
            if (cause != null) Button(cause.way!!, Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT) { cause.go?.invoke() }
            if (commits) {
                val words = when {
                    e.offersSkip && at != null -> stringResource(R.string.skip_photo, e.position(at))
                    n == 0 -> stringResource(R.string.try_again)
                    else -> pluralStringResource(R.plurals.export_resume, left, left)
                }
                val kind = if (cause != null) ButtonKind.NEUTRAL else ButtonKind.ACCENT
                Button(words, Modifier.fillMaxWidth(), icon = Icons.export, kind = kind) { if (e.offersSkip) m.skip() else m.resume() }
            }
        }
        // With a way on shown, View, Share and the change wait behind "Plus"; alone, they are the choices.
        val ways = (readOnly && left > 0) || cause != null || commits
        var more by rememberSaveable { mutableStateOf(!ways) }
        if (!more) TextKey(stringResource(R.string.ending_more), Modifier.padding(top = DS.Space.s)) { more = true }
        if (more) {
            if (n > 0) FootKeys(Modifier.padding(top = DS.Rhythm.keys)) {
                Button(stringResource(R.string.view), it, kind = ButtonKind.NEUTRAL) { view() }
                ShareKey(m, files, ButtonKind.NEUTRAL, it)
            }
            TextKey(stringResource(R.string.export_change), Modifier.padding(top = DS.Space.s)) { again() }
        }
    }
}

/** A sheet's secondary keys in one row at the primary key's edges, each given `it`, an equal share of the width. */
@Composable
private fun FootKeys(modifier: Modifier = Modifier, keys: @Composable RowScope.(Modifier) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.Rhythm.keys), verticalAlignment = Alignment.CenterVertically) {
        keys(Modifier.weight(1f))
    }
}

/** Where the files lie, by their last two folders; a tap opens it in Files, else its path is copied. */
@Composable
private fun FolderRow(m: RollModel, folder: String) {
    val context = LocalContext.current
    val copied = stringResource(R.string.path_copied)
    val said = leaf(folder)
    Row(
        Modifier
            .heightIn(min = DS.Touch.target)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                if (!openFolder(context, folder)) {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(said, folder))
                    m.tell(copied)
                }
            }
            .semantics { contentDescription = said },
        horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.folder, Modifier.size(DS.ExportStyle.chipIcon))
        Label(said, tone = Tone.INK2)
    }
}

/** A folder by its last two names, `roll › exports`: Compose cuts no line at its start, so the leaf is kept whole. */
internal fun leaf(folder: String): String = folder.split('/').filter { it.isNotEmpty() }.takeLast(2).joinToString(" › ")

/** `folder`'s document as the system's Files app names it: `primary:` on the phone's storage, a card by its volume. */
internal fun documentId(folder: String): String? {
    val phone = "/storage/emulated/0/"
    if (folder.startsWith(phone)) return "primary:" + folder.removePrefix(phone)
    val card = Regex("^/storage/([^/]+)/(.*)$").find(folder) ?: return null
    return card.groupValues[1] + ":" + card.groupValues[2]
}

/** `folder` opened in the system's Files app; false where none takes it. */
internal fun openFolder(context: Context, folder: String): Boolean {
    val id = documentId(folder) ?: return false
    val uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", id)
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

/** `paths` looked for at the tap off the main thread, then viewed (the first) or shared. */
internal fun lend(scope: CoroutineScope, context: Context, m: RollModel, paths: List<String>, gone: String, unlent: String, all: Boolean) = scope.launch {
    val files = withContext(Dispatchers.IO) { paths.map(::File).filter { it.isFile } }
    if (files.isEmpty()) return@launch m.tell(gone)
    if (!(if (all) share(context, files) else view(context, files.first()))) m.tell(unlent)
}
