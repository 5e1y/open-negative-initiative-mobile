package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dock
import fr.courtillon.onimobile.ds.DockState
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.rememberDockState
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
        var state: DockState? = null
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                Screen {
                    Box(Modifier.fillMaxSize().onPlaced { root = it.boundsInRoot().bottom }) {
                        val dock = rememberDockState().also { state = it }
                        // Scrolled to its end once the dock has measured itself, as a hand scrolls the grid after it.
                        if (dock.clearance > 0.dp) LazyColumn(Modifier.fillMaxSize(), rememberLazyListState(ITEMS - 1), PaddingValues(bottom = dock.reserve)) {
                            items(ITEMS) { i ->
                                Box(Modifier.fillMaxWidth().height(120.dp).onPlaced { if (i == ITEMS - 1) last = it.boundsInRoot().bottom })
                            }
                        }
                        Dock(dock) {
                            Button("Ouvrir un rouleau", Modifier.onPlaced { keyTop = it.boundsInRoot().top; keyHeight = it.size.height.toFloat() }, kind = ButtonKind.ACCENT, size = ButtonSize.DOCK, icon = Icons.plusBold) {}
                        }
                    }
                }
            }
        }
        paparazzi.gif(view, "dock", 0, 500, 10)
        val density = phone("fr").density.dpiValue / 160f
        val clearance = state!!.clearance.value * density
        assertEquals(root - keyTop, clearance, 1f)
        assertTrue("last item at $last, key at $keyTop", last > 0f && last <= keyTop)
        // The key keeps its 56 dp, and grows past it at a larger font.
        assertTrue(keyHeight >= DS.DockStyle.key.value * density - 1f)
        if (scale > 1f) assertTrue("key $keyHeight", keyHeight > DS.DockStyle.key.value * density)
    }

    private companion object {
        const val ITEMS = 12
    }
}

class DockTest : DockShots(1f)
class DockLargeFontTest : DockShots(1.3f)
