package fr.courtillon.onimobile.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import android.text.format.Formatter
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.Ending
import fr.courtillon.onimobile.roll.How
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.currentIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * An export's end in its sheet, one figure for every way it ends: what happened, what is kept and where, the engine's
 * words and the timings folded under Details, then the one next step; Close at the head, the choices one key away.
 */
@Composable
internal fun EndingBlock(m: RollModel, e: Ending, landed: Boolean, side: Boolean, again: () -> Unit, closed: () -> Unit, sheeted: Boolean = false) {
    val st = DS.ExportStyle
    // In the export sheet its head holds Close, its gutters the sides, its pinned foot the keys.
    BoxWithConstraints(Modifier.fillMaxWidth().then(if (sheeted) Modifier else Modifier.padding(DS.SectionStyle.inset))) {
        val small = side || maxWidth < st.figureFits
        var open by remember(e) { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Label(head(m, e), Modifier.weight(1f).padding(top = DS.Space.xs), role = TextRole.HEADING, wrap = true)
                // On its side the island's title row holds Close already.
                if (!side && !sheeted) Button("", Modifier.size(st.close), icon = Icons.cross, help = stringResource(R.string.close), kind = ButtonKind.KEYCAP) { closed() }
            }
            if (e.asked.size > 1 && e.written.isNotEmpty()) Figure(e, landed, small, Modifier.padding(top = DS.Space.s))
            Line(e, Modifier.padding(top = DS.Space.xs))
            Row(Modifier.fillMaxWidth().padding(top = DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
                Chip(m, e.folder)
                Box(Modifier.weight(1f))
                DetailsKey(open, Modifier.offset(x = DS.Space.s)) { open = !open }
            }
            if (m.folder?.let { e.written.isNotEmpty() && e.elsewhere(it) } == true) {
                Label(stringResource(R.string.elsewhere_note), role = TextRole.CAPTION, tone = Tone.TERTIARY, wrap = true)
            }
            Details(e, open, m.readOnly != null)
            // Its words on the column's edge, past the key's own padding.
            TextKey(stringResource(R.string.export_differently), Modifier.padding(top = DS.Space.xs, bottom = st.gap).offset(x = -DS.Space.s)) { again() }
            if (!sheeted) Foot(m, e)
        }
    }
}

/** What happened, in the person's words: the owner's "Roll developed" for a whole roll, else how it ended. */
@Composable
private fun head(m: RollModel, e: Ending): String {
    val at = e.failedAt
    return when (e.how) {
        How.DONE -> stringResource(
            when {
                !e.whole -> R.string.ending_finished
                e.asked.size == 1 -> R.string.ending_photo
                else -> R.string.ending_roll
            },
        )
        How.STOPPED -> stringResource(R.string.ending_stopped)
        How.FAILED -> when {
            at == null -> stringResource(if (m.readOnly != null) R.string.ending_read_only else R.string.ending_failed_folder)
            e.asked.size == 1 -> stringResource(R.string.ending_failed_this)
            else -> stringResource(R.string.ending_failed_photo, e.position(at))
        }
    }
}

/**
 * The photos kept, in the title face: counted up once as a whole export lands, or faded in, no celebration, with what
 * was asked after it when some are missing; at rest when the ending was told before it was laid (`landed` false).
 */
@Composable
private fun Figure(e: Ending, landed: Boolean, small: Boolean, modifier: Modifier) {
    val st = DS.ExportStyle
    val n = e.written.size
    val face = TextStyle(
        fontFamily = DS.Type.brandFamily,
        fontWeight = FontWeight.Black,
        fontSize = if (small) st.figureSide else st.figure,
        lineHeight = if (small) st.figureSideLine else st.figureLine,
        letterSpacing = st.figureTracking,
        color = DS.Ink.primary,
        fontFeatureSettings = "tnum",
    )
    val still = reducedMotion()
    val counted = landed && e.how == How.DONE && !still
    val shown = remember(e) { Animatable(if (counted) 0f else n.toFloat()) }
    val seen = remember(e) { Animatable(if (!landed || e.how == How.DONE || still) 1f else 0f) }
    LaunchedEffect(e) {
        if (counted) shown.animateTo(n.toFloat(), tween(st.countMs, easing = FastOutSlowInEasing))
        else seen.animateTo(1f, tween(st.fadeMs))
    }
    Row(modifier.graphicsLayer { alpha = seen.value }.semantics(mergeDescendants = true) {}) {
        BasicText("${shown.value.roundToInt()}", Modifier.alignByBaseline(), style = face)
        if (n < e.asked.size) BasicText(stringResource(R.string.figure_of, e.asked.size), Modifier.alignByBaseline(), style = face.copy(color = DS.Ink.tertiary))
    }
}

/** What the figure counts, the time it took and the files' size; a single photo's format and size; or that nothing moved. */
@Composable
private fun Line(e: Ending, modifier: Modifier) {
    val n = e.written.size
    val context = LocalContext.current
    // Summed off the main thread: a roll's files are dozens of disk reads.
    val bytes by produceState<Long?>(null, e) { value = withContext(Dispatchers.IO) { e.written.values.sumOf { File(it).length() } } }
    val size = bytes?.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) }
    val skipped = e.skipped.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.skipped, it, it) }
    val text = when {
        n == 0 -> stringResource(R.string.ending_nothing)
        e.asked.size == 1 -> listOfNotNull(stringResource(if (e.jpeg) R.string.jpeg else R.string.tiff), size).joinToString(SEPARATOR)
        else -> listOfNotNull(pluralStringResource(R.plurals.developed, n), duration(e.total), size, skipped).joinToString(SEPARATOR)
    }
    Label(text, modifier, role = TextRole.BODY, tone = Tone.SECONDARY, wrap = true)
}

/** The dot the voice sets between two facts of a line. */
private const val SEPARATOR = " · "

/** Where the files lie, by its last two folders; a tap opens it in Files, else its path is copied. */
@Composable
private fun Chip(m: RollModel, folder: String) {
    val st = DS.ExportStyle
    val context = LocalContext.current
    val copied = stringResource(R.string.path_copied)
    val said = leaf(folder)
    Box(
        Modifier
            .heightIn(min = DS.Touch.target)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                if (!openFolder(context, folder)) {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(said, folder))
                    m.tell(copied)
                }
            }
            .semantics { contentDescription = said },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.height(st.chip).clip(RoundedCornerShape(st.chipRadius)).background(DS.Colour.lifted).padding(horizontal = st.chipPadding),
            horizontalArrangement = Arrangement.spacedBy(DS.Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.folder, Modifier.size(st.chipGlyph))
            Label(said, role = TextRole.CAPTION, tone = Tone.SECONDARY)
        }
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

/** Details, a quiet key whose chevron turns as it unfolds. */
@Composable
private fun DetailsKey(open: Boolean, modifier: Modifier, toggled: () -> Unit) {
    val st = DS.ExportStyle
    val turn by animateFloatAsState(if (open) 180f else 0f, spring(DS.Motion.settleDamping, DS.Motion.settleStiffness), label = "chevron")
    val state = stringResource(if (open) R.string.fold_shown else R.string.fold_hidden)
    Row(
        modifier
            .heightIn(min = DS.Touch.target)
            .clip(RoundedCornerShape(DS.Corner.tile))
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = toggled)
            .semantics { stateDescription = state }
            .padding(horizontal = DS.Space.s),
        horizontalArrangement = Arrangement.spacedBy(DS.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(stringResource(R.string.details), role = TextRole.CAPTION, tone = Tone.SECONDARY)
        // The set's chevron points right: turned down, then up as the details open.
        Icon(Icons.chevronRight, Modifier.size(st.chevron).rotate(90f + turn))
    }
}

/**
 * What the export left for the desktop, unfolded under its key: a failure's own words, selectable and scrolling past
 * six lines, the time each stage took, and for a real fault the log to share, with what it holds.
 */
@Composable
internal fun Details(e: Ending, open: Boolean, readOnly: Boolean) {
    val st = DS.ExportStyle
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().animateContentSize(spring(DS.Motion.settleDamping, DS.Motion.settleStiffness)), verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
        if (!open) return@Column
        val failed = e.how == How.FAILED
        val reason = e.reason
        val exportStep = stringResource(R.string.export)
        if (failed && reason != null) {
            val most = with(LocalDensity.current) { DS.Type.captionLine.toDp() } * st.detailsLines
            Box(Modifier.heightIn(max = most).verticalScroll(rememberScrollState())) {
                SelectionContainer { Label(reason, role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true) }
            }
        }
        val s = e.seconds.map { decimal(it, 1) }
        if (s.size == 4) Label(stringResource(R.string.export_times, duration(e.total), s[0], s[1], s[2], s[3]), role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true)
        if (failed && !readOnly) {
            TextKey(stringResource(R.string.share_log), Modifier.offset(x = -DS.Space.s), icon = Icons.share) { shareLog(context, exportStep, logText(exportStep, "", "", e.reason.orEmpty(), versionOf(context))) }
            BasicText(stringResource(R.string.log_privacy), style = textStyle(TextRole.CAPTION, Tone.TERTIARY).copy(fontSize = st.privacy))
        }
    }
}

/**
 * The one next step, the sheet's one blue: Share once done, View beside it; after a stop or a failure the rest resumed,
 * a photo failing twice passed, or the folder tried again, View and Share as keycaps under it once files stand.
 */
@Composable
private fun Foot(m: RollModel, e: Ending) {
    val st = DS.ExportStyle
    val n = e.written.size
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gone = stringResource(R.string.files_gone)
    val unlent = stringResource(R.string.cannot_lend)
    val view = { lend(scope, context, m, e, gone, unlent, all = false) }
    val share = { lend(scope, context, m, e, gone, unlent, all = true) }
    if (e.how == How.DONE) {
        if (n > 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.CapStyle.gap)) {
            Button(stringResource(R.string.view), Modifier.width(st.view), kind = ButtonKind.KEYCAP) { view() }
            Button(stringResource(R.string.share), Modifier.weight(1f), icon = Icons.share, kind = ButtonKind.ACCENT) { share() }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(DS.CapStyle.gap)) {
        val left = e.left { m.marks.getOrNull(it)?.currentIn(e.jpeg) == true }.size
        val at = e.failedAt
        // A read-only roll with nothing written has no next step until such exports go elsewhere: Close alone.
        if (left > 0 && !(m.readOnly != null && n == 0)) {
            val words = when {
                e.offersSkip && at != null -> stringResource(R.string.skip_photo, e.position(at))
                n == 0 -> stringResource(R.string.try_again)
                else -> pluralStringResource(R.plurals.export_resume, left, left)
            }
            Button(words, Modifier.fillMaxWidth(), icon = Icons.share, kind = ButtonKind.ACCENT) { if (e.offersSkip) m.skip() else m.resume() }
        }
        if (n > 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.CapStyle.gap)) {
            Button(stringResource(R.string.view), Modifier.weight(1f), kind = ButtonKind.KEYCAP) { view() }
            Button(stringResource(R.string.share), Modifier.weight(1f), icon = Icons.share, kind = ButtonKind.KEYCAP) { share() }
        }
    }
}

/** The ending's next steps, for a sheet that pins them under its body. */
@Composable
internal fun EndingKeys(m: RollModel, e: Ending) = Foot(m, e)

/** The files the ending wrote, in the order asked, looked for at the tap off the main thread, then viewed or shared. */
private fun lend(scope: CoroutineScope, context: Context, m: RollModel, e: Ending, gone: String, unlent: String, all: Boolean) = scope.launch {
    val files = withContext(Dispatchers.IO) { e.asked.mapNotNull { e.written[it] }.map(::File).filter { it.isFile } }
    if (files.isEmpty()) return@launch m.tell(gone)
    if (!(if (all) share(context, files) else view(context, files.first()))) m.tell(unlent)
}
