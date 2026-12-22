package fr.courtillon.onimobile.update

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.steadyTop

/**
 * The update key, laid over Home at its top end for the time of development (owner's call, 2026-12-22): taking it out is
 * its one call in `MainActivity`. `starting` runs before an update, which ends the app; `under` lies below the key.
 */
@Composable
fun UpdateKey(starting: () -> Unit, under: @Composable () -> Unit = {}) {
    val context = LocalContext.current
    val said = when (val s = Updater.state) {
        Update.Idle -> stringResource(R.string.update_key)
        Update.Checking -> stringResource(R.string.update_checking)
        is Update.Current -> stringResource(R.string.update_current, s.code)
        is Update.Downloading -> stringResource(R.string.update_downloading, s.percent)
        Update.Installing -> stringResource(R.string.update_installing)
        Update.Failed -> stringResource(R.string.update_failed)
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
        Column(Modifier.padding(top = steadyTop()).gutters(), horizontalAlignment = Alignment.End) {
            Box(Modifier.height(DS.Touch.row), contentAlignment = Alignment.Center) {
                Button(said, size = ButtonSize.SMALL) {
                    starting()
                    Updater.start(context)
                }
            }
            under()
        }
    }
}
