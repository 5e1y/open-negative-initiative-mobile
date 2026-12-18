package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Held
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Quiet
import fr.courtillon.onimobile.ds.hollow
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/**
 * A quiet key pressed is its words sunk in the tabs' own hollow, drawn as Tabs draws it at the key's height, and
 * nothing else: no border, fill or ink of its own; at rest, its words on the bare ground.
 */
class QuietParityTest {
    private val capture = Capture()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = capture,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    private val band = DS.Touch.target * 2

    /** The largest channel difference between `now` and `reference`, each centred in a band of one page. */
    private fun delta(now: @Composable () -> Unit, reference: @Composable () -> Unit): Int {
        // Run a while, so a held finger's press has been heard and the key has sunk, then keep the last frame.
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                Screen {
                    Column {
                        Box(Modifier.fillMaxWidth().height(band), contentAlignment = Alignment.Center) { now() }
                        Box(Modifier.fillMaxWidth().height(band), contentAlignment = Alignment.Center) { reference() }
                    }
                }
            }
        }
        paparazzi.gif(view, "quiet", 0, SETTLED, FPS)
        val image = capture.image!!
        val tall = (band.value * phone("fr").density.dpiValue / 160f).toInt()
        var most = 0
        for (y in 0 until tall) for (x in 0 until image.width) {
            val (a, b) = image.getRGB(x, y) to image.getRGB(x, y + tall)
            for (shift in listOf(0, 8, 16)) most = maxOf(most, abs((a shr shift and 0xFF) - (b shr shift and 0xFF)))
        }
        return most
    }

    /** The tabs' hollow at the quiet key's height, its corners full, holding the key's words. */
    @Composable
    private fun TabsWell(sunk: Boolean) {
        val inset = (DS.ButtonStyle.height - DS.ButtonStyle.sunk) / 2
        Box(Modifier.height(DS.ButtonStyle.height), contentAlignment = Alignment.Center) {
            if (sunk) Box(Modifier.matchParentSize().padding(vertical = inset).hollow(DS.ButtonStyle.sunk / 2))
            Quiet(stringResource(R.string.stop), Icons.cross)
        }
    }

    @Test
    fun aPressedQuietKeySinksIntoTheTabsHollow() {
        val d = delta({ Button(stringResource(R.string.stop), icon = Icons.cross, kind = ButtonKind.QUIET, interaction = remember { Held() }) {} }, { TabsWell(true) })
        assertTrue("the pressed quiet key is not the tabs' hollow ($d)", d <= 1)
    }

    @Test
    fun aQuietKeyAtRestIsItsWordsAlone() {
        val d = delta({ Button(stringResource(R.string.stop), icon = Icons.cross, kind = ButtonKind.QUIET) {} }, { TabsWell(false) })
        assertTrue("the quiet key at rest draws more than its words ($d)", d <= 1)
    }

    @Test
    fun aRestingKeyIsToldFromAPressedOne() {
        val d = delta({ Button(stringResource(R.string.stop), icon = Icons.cross, kind = ButtonKind.QUIET) {} }, { TabsWell(true) })
        assertTrue("the hollow went unseen ($d)", d > 1)
    }
}

/** How long the page runs before its frame is kept, and how often it is drawn. */
private const val SETTLED = 600L
private const val FPS = 10
