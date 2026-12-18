package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Dialog as Window

/** Whether a dialog lies in place over its dimmed screen rather than in a window of its own: the shots draw one window. */
val LocalDialogInPlace = staticCompositionLocalOf { false }

/**
 * `ask::sheet`: a question on a veil over the dimmed window, its title, its message as a note, then its keys at
 * the card's right, the confirm last; `stacked`, its keys one under another, the whole card wide, the safe one first.
 */
@Composable
fun Dialog(question: String, detail: String, dismissed: () -> Unit, stacked: Boolean = false, keys: @Composable () -> Unit) {
    val card = @Composable {
        Column(
            Modifier
                .widthIn(max = DS.DialogStyle.width)
                .fillMaxWidth()
                .veil(DS.SheetStyle.radius)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(DS.SheetStyle.padding),
            verticalArrangement = Arrangement.spacedBy(DS.SheetStyle.gap),
        ) {
            Label(question, role = TextRole.SECTION, wrap = true)
            if (detail.isNotEmpty()) Note(detail)
            if (stacked) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) { keys() }
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.Space.s, Alignment.End)) { keys() }
        }
    }
    // The card keeps its own margin, wider than a screen's, so its corners never sit on the words' left edge below.
    val placed = Modifier.padding(horizontal = DS.DialogStyle.margin, vertical = DS.Touch.edge)
    if (LocalDialogInPlace.current) {
        Box(Modifier.fillMaxSize().background(DS.DialogStyle.veil).then(placed), contentAlignment = Alignment.Center) { card() }
        return
    }
    Window(onDismissRequest = dismissed, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // The window's dim is the design system's, so the screen under the card darkens as the shots show it.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(DS.DialogStyle.dim) }
        // The margin lies inside the window: a tap there is outside the card and dismisses, as one past the window does.
        val dismiss by rememberUpdatedState(dismissed)
        Box(
            Modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures { dismiss() } }.then(placed),
            contentAlignment = Alignment.Center,
        ) { card() }
    }
}
