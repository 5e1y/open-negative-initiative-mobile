package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Dialog as Window

/** Whether a dialog lies in place over its dimmed screen rather than in a window of its own: the shots draw one window. */
val LocalDialogInPlace = staticCompositionLocalOf { false }

/**
 * `ask::sheet`: a question on a raised card over the window's veil, its title, its message as a note, then its keys at
 * the card's right, the confirm last.
 */
@Composable
fun Dialog(question: String, detail: String, dismissed: () -> Unit, keys: @Composable RowScope.() -> Unit) {
    val card = @Composable {
        Column(
            Modifier
                .fillMaxWidth()
                .outward(DS.Colour.raised, DS.SheetStyle.radius)
                .padding(DS.SheetStyle.padding),
            verticalArrangement = Arrangement.spacedBy(DS.SheetStyle.gap),
        ) {
            Label(question, role = TextRole.SECTION, wrap = true)
            if (detail.isNotEmpty()) Note(detail)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.Space.s, Alignment.End), content = keys)
        }
    }
    if (LocalDialogInPlace.current) {
        Box(Modifier.fillMaxSize().background(DS.DialogStyle.veil).padding(DS.Touch.edge), contentAlignment = Alignment.Center) { card() }
        return
    }
    Window(onDismissRequest = dismissed) {
        // The window's dim is the design system's, so the screen under the card darkens as the shots show it.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(DS.DialogStyle.dim) }
        card()
    }
}
