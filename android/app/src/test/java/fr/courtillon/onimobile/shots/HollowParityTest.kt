package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Slider
import fr.courtillon.onimobile.ds.SliderFill
import fr.courtillon.onimobile.ds.Studio
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.SwitchFeel
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.cap
import fr.courtillon.onimobile.ds.onFirstLine
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.abs

/**
 * The hollows drawn by `Hollow` keep the pixels of the wells they replaced: the tabs', a switch's slot and a
 * slider's rail, each beside a frozen copy of its former drawing, within one level a channel.
 */
class HollowParityTest {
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

    // 336 px, a whole number of the gradients' dither tiles, so the two bands dither alike.
    private val band = 128.dp

    /** The largest channel difference between the drawing `now` and `before`, each in a band of the same page. */
    private fun delta(now: @Composable () -> Unit, before: @Composable () -> Unit): Int {
        paparazzi.snapshot {
            Screen {
                Column {
                    Box(Modifier.fillMaxWidth().height(band), contentAlignment = Alignment.Center) { now() }
                    Box(Modifier.fillMaxWidth().height(band), contentAlignment = Alignment.Center) { before() }
                }
            }
        }
        val image = capture.image!!
        val tall = (band.value * phone("fr").density.dpiValue / 160f).toInt()
        return largest(image, tall)
    }

    private fun largest(image: BufferedImage, tall: Int): Int {
        var most = 0
        for (y in 0 until tall) for (x in 0 until image.width) {
            val a = image.getRGB(x, y)
            val b = image.getRGB(x, y + tall)
            for (shift in listOf(0, 8, 16)) most = maxOf(most, abs((a shr shift and 0xFF) - (b shr shift and 0xFF)))
        }
        return most
    }

    @Test
    fun theTabsWellKeepsItsPixels() {
        val d = delta({ Tabs(listOf("", ""), -1) {} }, { Box(Modifier.fillMaxWidth().height(DS.TabsStyle.height).formerHollow(DS.TabsStyle.radius)) })
        assertTrue("the tabs' well moved by $d", d <= 1)
    }

    @Test
    fun aWellWhoseEdgeMovedIsCaught() {
        val edge = DS.TabsStyle.wellEdge.let { it.copy(alpha = it.alpha + 0x10 / 255f) }
        val d = delta(
            { Tabs(listOf("", ""), -1) {} },
            { Box(Modifier.fillMaxWidth().height(DS.TabsStyle.height).formerHollow(DS.TabsStyle.radius, edge = edge)) },
        )
        assertTrue("an edge 0x10 darker went unseen ($d)", d > 1)
    }

    @Test
    fun theSwitchSlotKeepsItsPixels() {
        for (on in listOf(false, true)) {
            val d = delta({ Switch("", on) {} }, { FormerSwitch(if (on) 1f else 0f) })
            assertTrue("the slot moved by $d, on $on", d <= 1)
        }
    }

    @Test
    fun theSliderRailKeepsItsPixels() {
        val fills = listOf(
            SliderFill.Level,
            SliderFill.Ramp(DS.Ramp.red),
            SliderFill.Bipolar(DS.Ramp.blue, DS.Ramp.yellow),
            SliderFill.Bipolar(DS.Colour.black, DS.Colour.white),
            SliderFill.Metal,
        )
        for (fill in fills) for (turned in listOf(false, true)) {
            val d = delta(
                { Slider("", "", 0.38f, Still, fill = fill, rest = 0.5f, notches = listOf(0.25f), turned = turned) },
                { FormerSlider(fill, 0.38f, 0.5f, listOf(0.25f), if (turned) 1f else 0f) },
            )
            assertTrue("the rail moved by $d, $fill, turned $turned", d <= 1)
        }
    }
}

// The wells as they were drawn before `Hollow`, frozen: the parity's reference.

private fun Modifier.formerHollow(r: Dp, floor: Color = DS.TabsStyle.floor, edge: Color = DS.TabsStyle.wellEdge): Modifier = drawWithContent {
    val radius = CornerRadius(r.toPx())
    val line = 1f * density
    drawRoundRect(DS.SliderStyle.lip, Offset(0f, line), size, radius)
    drawRoundRect(floor, cornerRadius = radius)
    val reach = DS.TabsStyle.reach.toPx() + DS.TabsStyle.drop.toPx()
    drawRoundRect(Brush.verticalGradient(listOf(DS.TabsStyle.shade, Color.Transparent), 0f, reach), cornerRadius = radius)
    drawRoundRect(edge, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), radius, style = Stroke(line))
    drawContent()
}

/** The former slot where the switch stands now: after its words, on their first line. */
@Composable
private fun FormerSwitch(along: Float) {
    Box(Modifier.fillMaxWidth().heightIn(min = DS.Touch.target), contentAlignment = Alignment.CenterStart) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Label("", Modifier.weight(1f).alignByBaseline(), wrap = true)
            val knob = DS.SliderStyle.knobWidth
            Box(onFirstLine().size(knob + DS.SwitchStyle.travel, DS.SliderStyle.knobHeight + DS.SliderStyle.knobGrow * 2).drawBehind { formerSlot(along) })
        }
    }
}

private fun DrawScope.formerSlot(along: Float) {
    val knob = DS.SliderStyle.knobWidth.toPx()
    val travel = DS.SwitchStyle.travel.toPx()
    val tall = DS.SwitchStyle.slot.toPx()
    val top = (size.height - tall) / 2
    val r = CornerRadius(tall / 2)
    val line = 1.dp.toPx()
    drawRoundRect(DS.SliderStyle.lip, Offset(0f, top + line), Size(size.width, tall), r)
    drawRoundRect(DS.Colour.ground, Offset(0f, top), Size(size.width, tall), r)
    val x = knob / 2 + travel * along
    // A switch on is the neutral grey up to the knob; off, nothing is lit.
    if (along > 0f) drawRoundRect(SwitchFeel.on, Offset(0f, top), Size(x, tall), r)
    val lamp = DS.ButtonStyle.lamp.toPx()
    val lampAt = Offset(knob + (travel - lamp) / 2 + lamp / 2, size.height / 2)
    drawCircle(DS.Colour.screen, lamp / 2, lampAt)
    drawCircle(DS.Ink.secondary, lamp / 2 - line / 2, lampAt, style = Stroke(line))
    val reach = DS.TabsStyle.reach.toPx()
    drawRoundRect(Brush.verticalGradient(listOf(DS.TabsStyle.shade, Color.Transparent), top, top + reach), Offset(0f, top), Size(size.width, tall), r)
    drawRoundRect(DS.TabsStyle.wellEdge, Offset(line / 2, top + line / 2), Size(size.width - line, tall - line), r, style = Stroke(line))
    val (w, h) = knob to DS.SliderStyle.knobHeight.toPx()
    val face = if (along > 0f) SwitchFeel.knobOn else DS.SliderStyle.knob
    cap(face, Offset(x - w / 2, (size.height - h) / 2), Size(w, h), minOf(w, h) / 2, made = Size(knob, DS.SliderStyle.knobHeight.toPx()))
}

@Composable
private fun FormerSlider(fill: SliderFill, at: Float, rest: Float, notches: List<Float>, deep: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(DS.SliderStyle.labelGap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Label("", Modifier.weight(1f))
            Label("", role = TextRole.VALUE, tone = if (deep > 0f) Tone.PRIMARY else Tone.SECONDARY)
        }
        val knob = DS.SliderStyle.knobWidth
        Box(
            Modifier.fillMaxWidth().height(DS.SliderStyle.row).drawWithCache {
                val thick = DS.SliderStyle.track.toPx()
                val rise = 1.dp.toPx() * 2
                val top = (size.height - thick) / 2
                val lip = Brush.verticalGradient(thick / (thick + rise) to DS.SliderStyle.lip, 1f to Studio.Sliders.wellLip.second, startY = top, endY = top + thick + rise)
                val metal = Brush.verticalGradient(
                    0f to DS.SliderStyle.metalDark, 1f / 3 to DS.SliderStyle.metalLight, 2f / 3 to DS.SliderStyle.metalLight, 1f to DS.SliderStyle.metalDark,
                    startY = top, endY = top + thick,
                )
                val plain = (fill as? SliderFill.Bipolar)?.let { Brush.horizontalGradient(listOf(it.low, it.high)) }
                onDrawBehind {
                    formerRail(fill, top, rise, lip, metal, plain, at, rest, notches, deep, knob.toPx())
                    formerKnob(at, deep, knob.toPx())
                }
            },
        )
    }
}

private fun DrawScope.formerRail(
    fill: SliderFill, top: Float, rise: Float, lip: Brush, metal: Brush, plain: Brush?, at: Float, rest: Float?, notches: List<Float>, deep: Float, knob: Float,
) {
    val thick = DS.SliderStyle.track.toPx()
    val round = CornerRadius(thick / 2)
    drawRoundRect(lip, Offset(0f, top), Size(size.width, thick + rise), CornerRadius(thick / 2 + 1))
    val ends = DS.SliderStyle.hueRest + (1f - DS.SliderStyle.hueRest) * deep
    val well = Offset(0f, top)
    val whole = Size(size.width, thick)
    when {
        fill is SliderFill.Bipolar && !hued(fill.low) && !hued(fill.high) -> plain?.let { drawRoundRect(it, well, whole, round) }
        fill is SliderFill.Bipolar -> {
            drawRoundRect(DS.Colour.rail, well, whole, round)
            val reach = DS.SliderStyle.hueReach
            val hues = Brush.horizontalGradient(
                0f to fill.low.copy(alpha = ends), reach to fill.low.copy(alpha = deep), 0.5f to fill.low.copy(alpha = 0f),
                0.5f to fill.high.copy(alpha = 0f), 1f - reach to fill.high.copy(alpha = deep), 1f to fill.high.copy(alpha = ends),
            )
            drawRoundRect(hues, well, whole, round)
        }
        else -> drawRoundRect(DS.Colour.rail, well, whole, round)
    }
    val reachTo = knob / 2 + (size.width - knob) * at
    val stretch = Size(reachTo, thick)
    when (fill) {
        SliderFill.Level -> drawRoundRect(DS.Colour.railLit, well, stretch, round)
        is SliderFill.Ramp -> {
            val lift = if (hued(fill.tint)) ends else 1f
            val ramp = Brush.horizontalGradient(
                listOf(fill.tint.copy(alpha = DS.SliderStyle.rampStart * lift), fill.tint.copy(alpha = DS.SliderStyle.rampEnd * lift)), 0f, reachTo,
            )
            drawRoundRect(ramp, well, stretch, round)
        }
        SliderFill.Metal -> drawRoundRect(metal, well, stretch, round)
        is SliderFill.Bipolar -> {}
    }
    val shade = DS.SliderStyle.shade * (DS.State.relief + (1f - DS.State.relief) * deep)
    drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = shade), Color.Transparent), top, top + thick), well, whole, round)
    drawRoundRect(DS.SliderStyle.edge, well, whole, round, style = Stroke(1.dp.toPx()))
    val tick = { x: Float, tall: Float, ink: Color ->
        val cx = knob / 2 + (size.width - knob) * x
        drawRect(ink, Offset(cx - 0.5.dp.toPx(), (size.height - tall) / 2), Size(1.dp.toPx(), tall))
    }
    for (n in notches) tick(n, DS.SliderStyle.notchTick.toPx(), DS.SliderStyle.notchInk)
    if (rest != null) tick(rest, DS.SliderStyle.restTick.toPx(), DS.Ink.secondary)
}

private fun DrawScope.formerKnob(at: Float, deep: Float, width: Float) {
    val grow = DS.SliderStyle.knobGrow.toPx() * deep
    val (w, h) = (width + 2 * grow) to (DS.SliderStyle.knobHeight.toPx() + 2 * grow)
    val cx = width / 2 + (size.width - width) * at
    val origin = Offset(cx - w / 2, (size.height - h) / 2)
    cap(DS.SliderStyle.knob, origin, Size(w, h), minOf(w, h) / 2, made = Size(width, DS.SliderStyle.knobHeight.toPx()))
    val grip = Studio.Sliders.gripInk.first
    val tall = DS.SliderStyle.grip.toPx()
    val gap = DS.SliderStyle.gripGap.toPx()
    val line = 1.dp.toPx()
    for (side in -1..1 step 2) drawRect(grip, Offset(cx + side * gap / 2 - line / 2, origin.y + (h - tall) / 2), Size(line, tall))
}

private fun hued(c: Color): Boolean {
    val most = maxOf(c.red, c.green, c.blue)
    val least = minOf(c.red, c.green, c.blue)
    return most > 0f && (most - least) / most > Studio.Sliders.hued
}
