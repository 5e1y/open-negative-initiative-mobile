package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** `ds::progress`: a thin round track filled to `fraction` in `ink` as the work goes, or a segment sweeping while it is unknown. */
@Composable
fun Progress(
    fraction: Float?,
    modifier: Modifier = Modifier,
    ink: Color = DS.Ink.selected,
) {
    val swing by sweep()
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(DS.ProgressStyle.height)
            .background(DS.Colour.track, RoundedCornerShape(DS.ProgressStyle.height)),
    ) {
        val eased by animateSettle((fraction ?: 0f).coerceIn(0f, 1f))
        // The fill settles on its spring but never past the track's ends.
        val width = if (fraction != null) maxWidth * eased.coerceIn(0f, 1f) else maxWidth * DS.ProgressStyle.segment
        val x = if (fraction != null) maxWidth * 0f else (maxWidth - width) * swing
        Box(Modifier.offset(x = x).width(width).fillMaxHeight().background(ink, RoundedCornerShape(DS.ProgressStyle.height)))
    }
}
