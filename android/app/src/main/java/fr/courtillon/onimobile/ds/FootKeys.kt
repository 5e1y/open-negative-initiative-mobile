package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Keys at a screen's foot, as far above it as the largest of `keyFoot`, the system's bar and its swipe zone: with the
 * bars hidden the bar's inset is none, the swipe zone stays.
 */
@Composable
fun Modifier.footKeys(): Modifier = noticeFloor().windowInsetsPadding(
    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
        .union(WindowInsets.mandatorySystemGestures.only(WindowInsetsSides.Bottom))
        .union(WindowInsets(bottom = OnItsSide.keyFoot)),
)
