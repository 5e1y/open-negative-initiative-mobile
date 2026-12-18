package fr.courtillon.onimobile.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import kotlin.math.max
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.IconStyle
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.ds.RingState
import fr.courtillon.onimobile.ds.RingStyle
import fr.courtillon.onimobile.ds.exportRing
import fr.courtillon.onimobile.roll.ExportJob
import fr.courtillon.onimobile.roll.Exports
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage

/** Where in its photo's file an export stands once the photo has reached `stage`: a rough share of the time each takes. */
internal fun share(stage: Stage?): Float = when (stage) {
    Stage.DECODING -> 0.1f
    Stage.RENDERING -> 0.4f
    Stage.ENCODING -> 0.8f
    Stage.WRITING -> 0.95f
    else -> 0f
}

/** How far an export of `total` photos stands, 0 to 1: those written and the share of the one in flight, a lone photo its own stages. */
internal fun fraction(p: Progress?, total: Int): Float {
    if (p == null || !p.running || total <= 0) return 0f
    return ((p.done.toFloat() + share(p.stage)) / total).coerceIn(0f, 1f)
}

/** The ring the export key wears: how much of it is filled, and what it tells. */
internal data class Ring(val fraction: Float, val state: RingState)

/**
 * The ring of export `job` on its roll's key: filling while it runs; closed once done, frozen where it halted, until
 * the person was shown that end; none before any export or after.
 */
internal fun ringOf(job: ExportJob?): Ring? = when {
    job == null -> null
    job.running -> Ring(fraction(job.progress, job.total), RingState.RUNNING)
    job.seen -> null
    job.halted -> Ring(if (job.total > 0) job.written.toFloat() / job.total else 0f, RingState.HALTED)
    else -> Ring(1f, RingState.DONE)
}

/** The quarter of the work an export has passed, 25, 50 or 75, which a screen reader is told once each; 0 before the first. */
internal fun quarter(fraction: Float): Int = (fraction * 4).toInt().coerceIn(0, 3) * 25

/**
 * Export's key in the bar and the rail: the one blue, sunk while its sheet is open, and while the roll's export runs
 * behind the screen a ring on its face; done, its glyph is a check awhile. `text` is its word where the bar holds one.
 */
@Composable
internal fun ExportKey(m: RollModel, text: String, sunk: Boolean, enabled: Boolean = true, clicked: () -> Unit) {
    val word = stringResource(R.string.export)
    val job = m.exportJob
    // Each export fills its own ring from empty: nothing of the last one's is animated back.
    key(job?.began) {
        val ring = ringOf(job)
        // The arc only grows through a run: a stage read before its count moves is held, never drawn back.
        val peak = remember { floatArrayOf(0f) }
        peak[0] = max(peak[0], ring?.fraction ?: 0f)
        val arc = animateFloatAsState(peak[0], tween(RingStyle.fillMs, easing = LinearOutSlowInEasing), label = "ring")
        val closed by remember { derivedStateOf { arc.value >= 1f } }
        val done = ring?.state == RingState.DONE
        // The check holds a moment, then the key lets go of an end the person has now seen.
        LaunchedEffect(done) {
            if (done) {
                delay(RingStyle.holdMs)
                Exports.seen()
            }
        }
        val at = job?.takeIf { it.running }?.let { ((it.progress?.takeIf { p -> p.running }?.done?.toInt() ?: 0) + 1).coerceAtMost(it.total) }
        val help = if (job != null && at != null) stringResource(R.string.exporting_help, at, job.total) else word
        val said = when {
            done -> stringResource(if (job?.whole == true) R.string.roll_developed else R.string.photo_developed)
            ring?.state == RingState.RUNNING && quarter(ring.fraction) > 0 -> stringResource(R.string.export_share_said, quarter(ring.fraction))
            else -> null
        }
        Box {
            Button(
                text, Modifier.exportRing({ arc.value }, ring?.state), help = help, size = ButtonSize.BAR, kind = ButtonKind.ACCENT, enabled = enabled, sunk = sunk,
                // The arc closes first, then the check takes the glyph's place.
                glyph = { ink -> ExportGlyph(done && closed, ink) },
            ) { clicked() }
            // A screen reader hears each quarter passed and the end, without the key being touched.
            if (said != null) Box(Modifier.size(Dp.Hairline).semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = said
            })
        }
    }
}

/** Export's glyph, the done check crossed over it while `checked`: the check pops in, the glyph comes back plainly. */
@Composable
private fun ExportGlyph(checked: Boolean, ink: Color) {
    val shown by animateFloatAsState(if (checked) 1f else 0f, tween(if (checked) DS.Motion.fadeInMs else RingStyle.returnMs), label = "check")
    // The check keeps its size while it fades away, and is small again only once gone.
    val scale by animateFloatAsState(
        if (checked) 1f else RingStyle.checkFrom,
        if (checked) Motion.pop() else snap(RingStyle.returnMs),
        label = "pop",
    )
    Box(Modifier.size(IconStyle.side)) {
        Icon(Icons.export, Modifier.matchParentSize().graphicsLayer { alpha = 1f - shown }, ink)
        Icon(Icons.check, Modifier.matchParentSize().graphicsLayer {
            alpha = shown
            scaleX = scale
            scaleY = scale
        }, ink)
    }
}

/** Seconds since `began`, on the clock that never jumps, ticking here alone so the sheet around it is not composed again. */
@Composable
internal fun elapsed(began: Long): Int {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(began) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(500)
        }
    }
    return ((now - began) / 1000).toInt().coerceAtLeast(0)
}

/** An export halted short of its end is seen once its summary shows: its key then lets go of the frozen ring. */
@Composable
internal fun Seen(job: ExportJob) {
    LaunchedEffect(job.began, job.halted) { if (job.halted) Exports.seen() }
}

private const val ASKED = "notify_asked"

/**
 * Leave to notify, asked once, as a roll's export first begins: what is done with it then. The export runs whatever
 * the answer, which only decides whether its progress and its end show outside the app.
 */
@Composable
internal fun notifyAsk(): (then: () -> Unit) -> Unit {
    // A screen laid outside an activity has no one to ask.
    if (LocalActivityResultRegistryOwner.current == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return { it() }
    val context = LocalContext.current
    var after by remember { mutableStateOf<(() -> Unit)?>(null) }
    val asking = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        after?.invoke()
        after = null
    }
    return { then ->
        val prefs = context.getSharedPreferences("roll", Context.MODE_PRIVATE)
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (granted || prefs.getBoolean(ASKED, false)) then() else {
            prefs.edit().putBoolean(ASKED, true).apply()
            after = then
            asking.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
