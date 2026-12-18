package fr.courtillon.onimobile.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import fr.courtillon.onimobile.ds.SheetKind
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.ds.BlockHead
import fr.courtillon.onimobile.ds.Group
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LazySheet
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.stacked
import fr.courtillon.onimobile.ds.part
import java.awt.image.BufferedImage
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalCutout
import fr.courtillon.onimobile.ds.NestPlate
import fr.courtillon.onimobile.ds.RhythmPlate
import fr.courtillon.onimobile.ds.gutters
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The rhythm's and the nested corners' plates, upright. */
class PlatesTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun rhythm() = paparazzi.snapshot("ds_rhythm") { Screen { Plate { RhythmPlate(Modifier.padding(top = DS.Rhythm.content)) } } }

    @Test
    fun nest() = paparazzi.snapshot("ds_nest") { Screen { Plate { NestPlate(Modifier.gutters().padding(top = DS.Rhythm.content)) } } }
}

/** The plates on a phone on its side, a cutout on its left: the gutter narrows to the wide one past the cutout. */
class PlatesLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr").copy(screenHeight = PAGE))

    @After
    fun after() = done()

    @Test
    fun rhythm() = paparazzi.snapshot("ds_rhythm_landscape") { Screen { Plate(cutout = true) { RhythmPlate(Modifier.padding(top = DS.Rhythm.content)) } } }

    @Test
    fun nest() = paparazzi.snapshot("ds_nest_landscape") { Screen { Plate(cutout = true) { NestPlate(Modifier.gutters().padding(top = DS.Rhythm.content)) } } }
}

/** A page on its side as tall as the rhythm's plate, its width a phone's: the gutters are what is shown. */
private const val PAGE = 1600

/** A plate on the screen's ground, a cutout drawn on its left and told to the gutters where `cutout`. */
@Composable
private fun Plate(cutout: Boolean = false, plate: @Composable () -> Unit) {
    Cutout(cutout) { Box(Modifier.fillMaxWidth()) { plate() } }
}

/**
 * A sheet scrolled a block down with more under it, its fades the only edges its body has; on its side it docks down
 * the right, a cutout on its own side (`cutEnd`), its gutter kept past it, or away, where it changes nothing.
 */
abstract class SheetFades(private val device: DeviceConfig, private val name: String, private val cutEnd: Boolean = false) {
    private var kept = 0
    private val inner = RuleGuard(AccentGuard.around(DENSITY), DENSITY)
    private val last = object : SnapshotHandler {
        override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int): SnapshotHandler.FrameHandler {
            val frame = inner.newFrameHandler(snapshot, 1, -1)
            kept = frameCount
            return object : SnapshotHandler.FrameHandler {
                override fun handle(image: BufferedImage) {
                    if (--kept == 0) frame.handle(image)
                }

                override fun close() = frame.close()
            }
        }

        override fun close() = inner.close()
    }

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = device,
        theme = "android:Theme.Material.NoActionBar",
        maxPercentDifference = 0.0,
        snapshotHandler = last,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    @Test
    fun scrolled() {
        val side = device.orientation == ScreenOrientation.LANDSCAPE
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                Screen {
                    Cutout(side, end = cutEnd) {
                        Box(Modifier.fillMaxSize(), contentAlignment = if (side) Alignment.CenterEnd else Alignment.BottomCenter) {
                            val rows = stringResource(fr.courtillon.onimobile.R.string.specimen_rows)
                            LazySheet(
                                stringResource(fr.courtillon.onimobile.R.string.settings),
                                if (side) Modifier.fillMaxHeight().width(DS.DialStyle.sheetSide) else Modifier.fillMaxWidth().fillMaxHeight(DS.SheetStyle.half),
                                kind = if (side) SheetKind.SIDE else SheetKind.RESTING,
                                closed = {},
                                state = rememberLazyListState(1, 0),
                            ) {
                                stacked(List(6) { it }, key = { it }, first = { Part.SECTION }, last = { Part.GROUP }) {
                                    BlockHead(stringResource(fr.courtillon.onimobile.R.string.specimen_block), true, Modifier.part(Part.SECTION)) {}
                                    Group(modifier = Modifier.part(Part.GROUP)) { repeat(3) { Label(rows) } }
                                }
                            }
                        }
                    }
                }
            }
        }
        paparazzi.gif(view, name, 0, SETTLED, FPS)
    }
}

class SheetFadesTest : SheetFades(phone("fr"), "ds_sheet_fades")

class SheetFadesLandscapeTest : SheetFades(phoneOnItsSide("fr"), "ds_sheet_fades_landscape", cutEnd = true)

class SheetFadesAwayTest : SheetFades(phoneOnItsSide("fr"), "ds_sheet_fades_landscape_away")

private val DENSITY = phone("fr").density.dpiValue / 160f

/** Past the fades' time, and how often the sheet is drawn until then. */
private const val SETTLED = 600L
private const val FPS = 10
