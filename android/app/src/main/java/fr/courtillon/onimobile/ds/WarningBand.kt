package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** `ds::note` warning: a triangle and the sentence in the warning's orange on the panel itself, no band; keys may follow. */
@Composable
fun WarningBand(text: String, modifier: Modifier = Modifier, keys: @Composable ColumnScope.() -> Unit = {}) {
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(DS.Space.xs),
    ) {
        Icon(Icons.warning, Modifier.size(DS.ButtonStyle.icon), DS.Colour.warning)
        Note(text, warning = true)
        keys()
    }
}
