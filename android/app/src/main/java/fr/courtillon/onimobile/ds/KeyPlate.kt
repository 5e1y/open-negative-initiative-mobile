package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Soft keycaps side by side, a breath between each; a key given `Modifier.weight(1f)` shares the row's width. */
@Composable
fun KeyPlate(modifier: Modifier = Modifier, keys: @Composable RowScope.() -> Unit) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(DS.PillowStyle.gap),
        content = keys,
    )
}
