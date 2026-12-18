package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.roll.Exports
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * The moments the roll's work reaches with no finger on the screen, felt whichever screen or sheet is up: a roll ready
 * and an export done signed, a folder with no photo refused, a film base read, the files an export writes ticked.
 */
@Composable
fun Moments(m: RollModel) {
    val haptics = LocalHaptics.current
    // Each flow skips the value it starts on, so an activity made again never replays what was already felt.
    LaunchedEffect(m, haptics) {
        launch { snapshotFlow { m.readied }.drop(1).collect { haptics.signature() } }
        launch { snapshotFlow { m.refused }.drop(1).collect { haptics.refuse() } }
        launch { snapshotFlow { m.basePicked }.drop(1).collect { haptics.commit() } }
        // The process's export, whichever roll is open: its end is felt once, however often its roll is opened again;
        // a stop has its word at the press, and an error is not punished (R1).
        launch { snapshotFlow { Exports.job?.takeIf { !it.running && !it.halted }?.began }.drop(1).filterNotNull().collect { haptics.signature() } }
        // Every file but the last, which the export's signature tells.
        launch {
            snapshotFlow { Exports.job?.takeIf { it.running }?.progress?.takeIf { it.running }?.let { it.done to it.total } }.drop(1).filterNotNull()
                .filter { (done, total) -> done in 1u until total }.collect { haptics.written() }
        }
    }
}
