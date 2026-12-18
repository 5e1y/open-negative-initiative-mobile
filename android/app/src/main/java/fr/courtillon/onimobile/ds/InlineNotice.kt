package fr.courtillon.onimobile.ds

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import fr.courtillon.onimobile.R

/**
 * A fact that asks nothing, laid in the screen's flow as a capsule: `text`, then `hint` under it, an `action` text key
 * when there is more to see, and a close key. It slides a little down as it fades in, its room closing as it goes.
 */
@Composable
fun InlineNotice(
    shown: Boolean,
    text: String,
    onGone: () -> Unit,
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(),
    hint: String? = null,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    // Under reduced motion, or drawn as a still picture, it is simply there.
    val still = reducedMotion() || LocalInspectionMode.current
    val state = remember { MutableTransitionState(still && shown) }
    state.targetState = shown
    val slide = with(LocalDensity.current) { DS.InlineNoticeStyle.slide.roundToPx() }
    AnimatedVisibility(
        state,
        modifier,
        enter = if (still) EnterTransition.None else fadeIn(Tweens.fadeIn()) + slideInVertically(DS.Motion.SETTLE.spec()) { -slide },
        exit = if (still) ExitTransition.None else fadeOut(Tweens.fadeOut()) + shrinkVertically(DS.Motion.SETTLE.spec()),
    ) { Box(Modifier.padding(padding)) { Capsule(text, hint, action, onAction, onGone) } }
}

@Composable
private fun Capsule(text: String, hint: String?, action: String?, onAction: () -> Unit, onGone: () -> Unit) {
    val s = DS.InlineNoticeStyle
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (hint == null) s.height else s.tall)
            .background(s.fill, DS.Corner.full)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(start = s.padding, top = s.lines, bottom = s.lines)) {
            BasicText(text, style = textStyle(TextRole.BODY).copy(fontWeight = FontWeight.Medium))
            if (hint != null) BasicText(hint, style = textStyle(TextRole.VALUE, Tone.SECONDARY), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (action != null) Box(
            Modifier
                .heightIn(min = s.close)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onAction)
                .padding(horizontal = s.keyPadding),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(action, style = textStyle(TextRole.VALUE).copy(fontWeight = DS.Type.strong), maxLines = 1)
        }
        val help = stringResource(R.string.close)
        Box(
            Modifier
                .size(s.close)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onGone)
                .semantics { contentDescription = help },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.cross, Modifier.size(s.glyph), s.glyphInk)
        }
    }
}
