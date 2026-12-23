package fr.courtillon.onimobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.LookStyle
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.wholeInRoot
import fr.courtillon.onimobile.roll.Aside
import fr.courtillon.onimobile.roll.HeldLook
import fr.courtillon.onimobile.roll.LookOffer
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * What a touch just did, said a moment at the stage's head on the side plate's ground: no key, and no touch of its own,
 * so the finger's next swipe is the photo's.
 */
@Composable
internal fun AsideSaid(m: RollModel, modifier: Modifier = Modifier) {
    val said = m.aside
    // The words stay while they fade.
    val last = remember { arrayOfNulls<Aside>(1) }
    if (said != null) last[0] = said
    val access = LocalAccessibilityManager.current
    LaunchedEffect(said) {
        if (said == null) return@LaunchedEffect
        val life = DS.NoticeStyle.asideLife
        delay(access?.calculateRecommendedTimeoutMillis(life, containsText = true) ?: life)
        m.asideGone(said)
    }
    val opacity = fade(said != null)
    val there by remember { derivedStateOf { opacity.value > 0f } }
    if (said == null && !there) return
    BeforePlate(last[0]?.words ?: return, modifier.graphicsLayer { alpha = opacity.value }.semantics { liveRegion = LiveRegionMode.Polite })
}

/** A key growing into its place by `share`, across or `upright`, what stands beside it making room. */
internal fun Modifier.growing(upright: Boolean = false, share: () -> Float): Modifier = layout { measurable, c ->
    val p = measurable.measure(c)
    val s = share().coerceIn(0f, 1f)
    if (upright) layout(p.width, (p.height * s).roundToInt()) { p.place(0, 0) }
    else layout((p.width * s).roundToInt(), p.height) { p.place(0, 0) }
}.graphicsLayer { share().let { scaleX = it; scaleY = it; alpha = it.coerceIn(0f, 1f) } }

/**
 * The held look's key beside the tools, or under them `upright`: the photo it was copied from in a disc, a tap laying it
 * on the open photo; on that photo itself a cross lets it go. It comes by growing into its place, the tools making room,
 * and goes once its look lies on the photo.
 */
@Composable
internal fun LookKey(m: RollModel, live: Boolean, upright: Boolean = false) {
    val offer = m.lookOffer.takeIf { live }
    val look = m.copied
    val last = remember { arrayOfNulls<HeldLook>(1) }
    if (look != null) last[0] = look
    val share = animateChrome(if (offer != null) 1f else 0f)
    val there by remember(share) { derivedStateOf { share.value > 0f } }
    if (offer == null && !there) return
    val held = last[0] ?: return
    val turning = LocalTurning.current
    val haptics = LocalHaptics.current
    val own by fade(offer == LookOffer.DROP)
    val interaction = remember { MutableInteractionSource() }
    val down by interaction.collectIsPressedAsState()
    val veil by fade(down)
    val said = stringResource(if (offer == LookOffer.DROP) R.string.look_drop else R.string.paste_here)
    Box(
        Modifier
            .growing(upright) { share.value }
            .size(DS.Touch.target)
            .clickable(interaction, null, enabled = offer != null, role = Role.Button) {
                haptics.tick()
                when (offer) {
                    LookOffer.PASTE -> turning?.redraw { m.pasteHere() } ?: m.pasteHere()
                    LookOffer.DROP -> m.dropLook()
                    null -> {}
                }
            }
            .semantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(LookStyle.disc).onGloballyPositioned { m.lookAt = it.wholeInRoot() }
                .clip(CircleShape).background(DS.Colour.control),
            contentAlignment = Alignment.Center,
        ) {
            held.face?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - (1f - LookStyle.own) * own }, contentScale = ContentScale.Crop) }
                ?: Icon(Icons.paste, Modifier.size(LookStyle.glyph).graphicsLayer { alpha = 1f - own }, DS.Colour.ink)
            Icon(Icons.cross, Modifier.size(LookStyle.glyph).graphicsLayer { alpha = own }, DS.Colour.ink)
            Box(Modifier.fillMaxSize().drawBehind { drawRect(DS.Colour.ground, alpha = veil * LookStyle.own) }.border(LookStyle.ring, DS.Colour.ink, CircleShape))
        }
    }
}

/** A look just copied: its photo leaves from `photo`, in the editor's box, and goes into its key; nothing flies when motion is reduced. */
@Composable
internal fun LookFlight(m: RollModel, photo: () -> Rect?) {
    val reduced = reducedMotion()
    val from by rememberUpdatedState(photo)
    var flown by remember { mutableStateOf(m.copied?.id) }
    var flying by remember { mutableStateOf<Pair<HeldLook, Rect>?>(null) }
    var box by remember { mutableStateOf(Rect.Zero) }
    val way = remember { motionShare(0f) }
    val look = m.copied
    LaunchedEffect(look?.id) {
        if (look == null || look.id == flown) return@LaunchedEffect
        flown = look.id
        val at = from()
        if (reduced || at == null || look.face == null) return@LaunchedEffect
        way.snapTo(0f)
        flying = look to at
        try {
            way.easeTo(1f, LookStyle.flyMs, reduced = false, Curve.STANDARD)
        } finally {
            flying = null
        }
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned { box = it.wholeInRoot() }) {
        val (held, start) = flying ?: return@Box
        val face = m.copied?.takeIf { it.id == held.id }?.face ?: held.face ?: return@Box
        Image(
            face, null, contentScale = ContentScale.Crop,
            modifier = Modifier
                .layout { measurable, c ->
                    val r = lerp(start, landing(m, box, start), way.value)
                    val p = measurable.measure(c.copy(r.width.roundToInt(), r.width.roundToInt(), r.height.roundToInt(), r.height.roundToInt()))
                    layout(c.maxWidth, c.maxHeight) { p.place(r.left.roundToInt(), r.top.roundToInt()) }
                }
                .graphicsLayer {
                    alpha = ((1f - way.value) / LookStyle.fadeOver).coerceIn(0f, 1f)
                    shape = RoundedCornerShape((way.value * 50).roundToInt())
                    clip = true
                },
        )
    }
}

/** The key's place in `box`; the foot of it, under `start`, until it is laid. */
private fun landing(m: RollModel, box: Rect, start: Rect): Rect =
    m.lookAt?.translate(-box.topLeft) ?: Rect(start.center.x, max(start.bottom, box.height), start.center.x, max(start.bottom, box.height))
