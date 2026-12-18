package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dock
import fr.courtillon.onimobile.ds.DockState
import fr.courtillon.onimobile.ds.Icons
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The dock reports where its key's top stands, so the last item of a list scrolled to its end lies whole above the key. */
abstract class DockShots(private val scale: Float) {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr").copy(fontScale = scale),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = Capture(),
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    @Test
    fun theLastItemScrollsClearOfTheKey() {
        var (root, keyTop, keyHeight, last) = listOf(0f, 0f, 0f, 0f)
        // The dock alone first: what it reports of itself, then the list laid with it in one frame. A list waiting on
        // the report to recompose would hang on Compose's global dispatcher, which outlives each Paparazzi session.
        val measured = DockState()
        paparazzi.snapshot("dock_alone") { Screen { Box(Modifier.fillMaxSize()) { Dock(measured) { Key { _, _ -> } } } } }
        assertTrue(measured.clearance > 0.dp)
        paparazzi.snapshot("dock") {
            Screen {
                Box(Modifier.fillMaxSize().onPlaced { root = it.boundsInRoot().bottom }) {
                    val dock = remember { DockState().apply { clearance = measured.clearance } }
                    LazyColumn(Modifier.fillMaxSize(), rememberLazyListState(ITEMS - 1), PaddingValues(bottom = dock.reserve)) {
                        items(ITEMS) { i ->
                            Box(Modifier.fillMaxWidth().height(120.dp).onPlaced { if (i == ITEMS - 1) last = it.boundsInRoot().bottom })
                        }
                    }
                    Dock(dock) { Key { top, height -> keyTop = top; keyHeight = height } }
                }
            }
        }
        val density = phone("fr").density.dpiValue / 160f
        assertEquals(root - keyTop, measured.clearance.value * density, 1f)
        assertTrue("last item at $last, key at $keyTop", last > 0f && last <= keyTop)
        // The key keeps its 56 dp, and grows past it at a larger font.
        assertTrue(keyHeight >= DS.DockStyle.key.value * density - 1f)
        if (scale > 1f) assertTrue("key $keyHeight", keyHeight > DS.DockStyle.key.value * density)
    }

    /** The open key, telling where its top stands and how tall it is. */
    @Composable
    private fun Key(placed: (Float, Float) -> Unit) {
        Button("Ouvrir un rouleau", Modifier.onPlaced { placed(it.boundsInRoot().top, it.size.height.toFloat()) }, kind = ButtonKind.ACCENT, size = ButtonSize.DOCK, icon = Icons.plusBold) {}
    }

    private companion object {
        const val ITEMS = 12
    }
}

class DockTest : DockShots(1f)
class DockLargeFontTest : DockShots(1.3f)
