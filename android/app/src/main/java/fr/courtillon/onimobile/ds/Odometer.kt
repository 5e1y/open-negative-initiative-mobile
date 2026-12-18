package fr.courtillon.onimobile.ds

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle

/**
 * A value's figures as the engine words them, tabular, changing in place: no figure rolls (direction §5.2). The words
 * are the caller's, only styled, and read as one.
 */
@Composable
fun Odometer(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    BasicText(text, modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }, style = style.copy(fontFeatureSettings = DS.Type.figures), maxLines = 1)
}
