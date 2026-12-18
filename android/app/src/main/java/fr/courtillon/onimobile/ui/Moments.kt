package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The moments the roll's work reaches with no finger on the screen, felt whichever screen or sheet is up: a roll ready
 * signed, a folder with no photo refused, the files an export writes ticked.
 */
@Composable
fun Moments(m: RollModel) {
    val haptics = LocalHaptics.current
    // Each flow skips the value it starts on, so an activity made again never replays what was already felt.
    LaunchedEffect(m, haptics) {
        launch { snapshotFlow { m.readied }.drop(1).collect { haptics.signature() } }
        launch { snapshotFlow { m.refused }.drop(1).collect { haptics.refuse() } }
        // Each file an export lands, a burst felt once; the end is the sheet's count arriving.
        launch { snapshotFlow { m.export }.collectLatest { session -> session.landed.collect { haptics.written() } } }
    }
}
