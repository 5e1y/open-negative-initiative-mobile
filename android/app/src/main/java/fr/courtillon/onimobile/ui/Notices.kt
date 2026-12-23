package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arrive
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalAccentHeld
import fr.courtillon.onimobile.ds.LocalNoticeFloors
import fr.courtillon.onimobile.ds.NoticeCapsule
import fr.courtillon.onimobile.ds.NoticeHost
import fr.courtillon.onimobile.ds.NoticeFloors
import fr.courtillon.onimobile.ds.TroubleCard
import fr.courtillon.onimobile.roll.Notice
import fr.courtillon.onimobile.roll.NoticeAction
import fr.courtillon.onimobile.roll.NoticeKind
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Cause
import fr.courtillon.onimobile.roll.causeOf
import fr.courtillon.onimobile.roll.osLine
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.Trouble
import uniffi.oni_mobile_ffi.Film

/** The notice for the screen shown: one of its own, or one for any screen. */
fun RollModel.noticeHere(): Notice? = notice?.takeIf { it.on == null || it.on == step }

/**
 * The app over its screens: the screen's notice at its foot, over what floats there, the trouble's card over all (its
 * Details open if `details`); while a card is up, its key is the one blue.
 */
@Composable
fun Over(m: RollModel, details: Boolean = false, screens: @Composable () -> Unit) {
    val floors = remember { NoticeFloors() }
    CompositionLocalProvider(LocalNoticeFloors provides floors, LocalAccentHeld provides (m.trouble != null)) {
        Box(Modifier.fillMaxSize()) {
            screens()
            NoticeHost(floors, Modifier.fillMaxSize()) {
                NoticeShown(m)
                // The roll's orientation offered, over the editor's foot as every notice.
                if (m.step == Step.EDITOR) OrientNotice(m)
            }
            m.trouble?.let { t -> key(t) { TroubleShown(m, t, details) } }
        }
    }
}

/** A notice's words and glyph. */
private fun words(kind: NoticeKind): Pair<Int, ImageVector> = when (kind) {
    NoticeKind.FALLBACK -> R.string.notice_fallback to Icons.info
    NoticeKind.UNLENT -> R.string.notice_unlent to Icons.share
    NoticeKind.BASE_SET -> R.string.notice_base_set to Icons.check
    NoticeKind.ROLL_BASE_SET -> R.string.notice_roll_base_set to Icons.check
    NoticeKind.EXPORTS_SKIPPED -> R.string.notice_exports_skipped to Icons.info
    NoticeKind.RESTORED -> R.string.notice_restored to Icons.check
    NoticeKind.CLOSED_MEMORY -> R.string.notice_closed_memory to Icons.info
    NoticeKind.CLOSED_CRASH -> R.string.told_crash to Icons.info
    NoticeKind.CLOSED_PREPARE -> R.string.told_prepare to Icons.info
    NoticeKind.FIXED_INNER -> R.string.notice_fallback to Icons.info
    NoticeKind.PREP_STOPPED -> R.string.prep_stopped to Icons.info
    NoticeKind.PREP_FAILED -> R.string.prep_failed to Icons.info
    NoticeKind.WHISPER_BEFORE -> R.string.whisper_before to Icons.info
    NoticeKind.WHISPER_FULL -> R.string.whisper_full to Icons.info
    NoticeKind.WHISPER_MARKS -> R.string.whisper_marks to Icons.info
    NoticeKind.RESET -> R.string.notice_reset to Icons.restore
    // Its count of photos given with the notice, in words of their own.
    NoticeKind.PASTED -> R.string.app_name to Icons.check
    NoticeKind.PREPARE_WAITS -> R.string.prepare_waits to Icons.info
    NoticeKind.PHOTO_EXPORTED -> R.string.photo_exported to Icons.check
    // Words of their own, given with the notice.
    NoticeKind.SAID -> R.string.app_name to Icons.info
}

/** The notice for the screen shown coming down into its place, a newer one taking its place. */
@Composable
private fun NoticeShown(m: RollModel) {
    Arrive(m.noticeHere(), from = DS.NoticeStyle.from) { n ->
        if (n == null) return@Arrive
        val (said, glyph) = words(n.kind)
        val (context, scope) = LocalContext.current to rememberCoroutineScope()
        val (gone, unlent) = stringResource(R.string.files_gone) to stringResource(R.string.cannot_lend)
        val action = when (n.action) {
            is NoticeAction.Undo -> stringResource(R.string.undo)
            is NoticeAction.Details -> stringResource(R.string.details_action)
            is NoticeAction.Act -> stringResource(n.action.label)
            is NoticeAction.View -> stringResource(R.string.view)
            null -> null
        }
        NoticeCapsule(n.words ?: stringResource(said), glyph, action, onAction = {
            m.noticeGone(n)
            when (val a = n.action) {
                is NoticeAction.Undo -> a.run()
                // The words behind the fact, said whole with the log to share.
                is NoticeAction.Details -> {
                    val kind = if (n.kind == NoticeKind.PREP_FAILED) Trouble.Kind.MEASURE else Trouble.Kind.OTHER
                    m.raise(Trouble(kind, a.reason, fault = true), again = true)
                }
                is NoticeAction.Act -> a.run()
                is NoticeAction.View -> lend(scope, context, m, listOf(a.path), gone, unlent, all = false)
                null -> {}
            }
        }, onGone = { m.noticeGone(n) }, failed = n.kind == NoticeKind.PREP_FAILED || n.kind == NoticeKind.UNLENT,
            // Said as the hand goes on to the next photo: its swipe is the photo's.
            through = n.kind == NoticeKind.BASE_SET || n.kind == NoticeKind.ROLL_BASE_SET)
    }
}

/**
 * The card's words for `t` by where it came from: its title, what is kept, its way on, the reason shown under Details;
 * `go` the act of a way that fits a known cause, `second` the way on it leaves neutral beside it.
 */
private data class Words(
    val title: String,
    val kept: String,
    val key: String?,
    val reason: String,
    val go: (() -> Unit)? = null,
    val second: String? = null,
    val secondGo: (() -> Unit)? = null,
)

@Composable
private fun words(t: Trouble): Words {
    val res = LocalContext.current.resources
    val way = t.recover != null
    return when (t.kind) {
        // A folder with no photo is no fault: what it lacks is the whole of what is said.
        Trouble.Kind.OPEN_ROLL -> Words(
            stringResource(R.string.trouble_open_roll_title),
            // The cause in plain words first, the reassurance second.
            if (t.fault) stringResource(R.string.open_roll_unreadable) + " " + stringResource(R.string.trouble_open_roll_kept) else stringResource(R.string.open_roll_empty),
            if (way) stringResource(R.string.trouble_open_roll_key) else null,
            if (t.fault) t.reason else "",
            // The same folder opened once more, beside another one chosen.
            second = if (t.fault && t.retry != null) stringResource(R.string.try_again) else null,
            secondGo = t.retry,
        )
        Trouble.Kind.READ_ONLY -> {
            // A refusal is healed in the access settings; any other cause by another folder.
            val access = causeWords(Cause.REFUSED)?.go.takeIf { causeOf(t.reason) == Cause.REFUSED }
            Words(
                stringResource(R.string.trouble_read_only_title),
                stringResource(R.string.trouble_read_only_kept) + " " + stringResource(R.string.trouble_read_only_exports),
                when {
                    access != null -> stringResource(R.string.allow_access)
                    way -> stringResource(R.string.trouble_open_roll_key)
                    else -> null
                },
                t.reason,
                go = access,
            )
        }
        Trouble.Kind.OPEN_PHOTO -> Words(
            stringResource(R.string.trouble_open_photo_title),
            stringResource(R.string.trouble_open_photo_kept),
            if (!way) null else stringResource(if (t.onward) R.string.trouble_open_photo_next else R.string.trouble_open_photo_key),
            t.reason,
        )
        Trouble.Kind.EXPORT -> {
            val (at, of) = decimal((t.n + 1).toDouble(), 0) to decimal(t.total.toDouble(), 0)
            // The cause is the headline when the engine's words say it; its own way on then takes the blue.
            val cause = causeWords(causeOf(t.reason))
            val resume = if (way) stringResource(R.string.trouble_export_key, at, of) else null
            // Beside a cause's own way, resuming reads as the sheet's ending says it: the photos left.
            val left = (t.total - t.n).coerceAtLeast(1)
            val rest = if (way) res.getQuantityString(R.plurals.export_resume, left, left) else null
            Words(
                cause?.head ?: stringResource(R.string.trouble_export_title, at, of),
                if (t.n == 0) stringResource(R.string.trouble_export_kept_none) else res.getQuantityString(R.plurals.trouble_export_kept, t.n, decimal(t.n.toDouble(), 0)),
                cause?.way ?: resume,
                if (cause != null) osLine(t.reason) else t.reason,
                go = cause?.go,
                second = rest.takeIf { cause?.way != null },
            )
        }
        Trouble.Kind.KEEP -> Words(
            stringResource(R.string.trouble_keep_title),
            stringResource(R.string.trouble_keep_kept),
            if (way) stringResource(R.string.trouble_keep_key) else null,
            t.reason,
        )
        Trouble.Kind.MEASURE -> Words(stringResource(R.string.trouble_measure_title), stringResource(R.string.trouble_measure_kept), null, t.reason)
        Trouble.Kind.OTHER -> Words(stringResource(R.string.trouble_other_title), stringResource(R.string.trouble_other_kept), null, t.reason)
    }
}

/** The step a log share says it came from. */
private fun stepOf(m: RollModel, t: Trouble): Int = when {
    t.kind == Trouble.Kind.EXPORT || m.exporting -> R.string.log_step_export
    m.step == Step.HOME -> R.string.log_step_home
    m.step == Step.EDITOR -> R.string.log_step_edit
    else -> R.string.log_step_prepare
}

/** Trouble `t` said on its card, its key running its way on; the log shared with what the card said, for a fault. */
@Composable
private fun TroubleShown(m: RollModel, t: Trouble, details: Boolean) {
    val context = LocalContext.current
    val w = words(t)
    val step = stringResource(stepOf(m, t))
    val film = stringResource(if (m.film == Film.COLOUR) R.string.colour_negative else R.string.bw_negative)
    val stock = m.brands.flatMap { it.stocks }.firstOrNull { it.key == m.stock }?.name ?: m.stock.orEmpty()
    TroubleCard(
        w.title,
        w.kept,
        w.reason,
        w.key,
        onKey = {
            m.closeTrouble()
            (w.go ?: t.recover)?.invoke()
        },
        second = w.second,
        onSecond = {
            m.closeTrouble()
            (w.secondGo ?: t.recover)?.invoke()
        },
        onClose = { m.closeTrouble() },
        onShare = if (t.fault) ({ shareLog(context, w.title, logText(step, film, stock, t.reason, versionOf(context))) }) else null,
        details = details,
    )
}
