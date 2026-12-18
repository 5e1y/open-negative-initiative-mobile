package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.roll.How
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * The moments the roll's work reaches with no finger on the screen, felt whichever screen or sheet is up: a roll ready
 * and an export done signed, a folder with no photo refused, the files an export writes ticked.
 */
@Composable
fun Moments(m: RollModel) {
    val haptics = LocalHaptics.current
    // Each flow skips the value it starts on, so an activity made again never replays what was already felt.
    LaunchedEffect(m, haptics) {
        launch { snapshotFlow { m.readied }.drop(1).collect { haptics.signature() } }
        launch { snapshotFlow { m.refused }.drop(1).collect { haptics.refuse() } }
        // An export done is signed, skips or not; a stop has its word at the press, and an error is not punished (R1).
        launch { snapshotFlow { m.ending }.drop(1).filterNotNull().filter { it.how == How.DONE }.collect { haptics.signature() } }
        // Every file but the last, which the export's signature tells.
        launch {
            snapshotFlow { m.progress?.takeIf { m.exporting && it.running }?.let { it.done to it.total } }.drop(1).filterNotNull()
                .filter { (done, total) -> done in 1u until total }.collect { haptics.written() }
        }
    }
}
