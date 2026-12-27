package fr.courtillon.onimobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.WindowGeometry
import fr.courtillon.onimobile.ds.WindowPaths
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.baseIcon
import fr.courtillon.onimobile.ds.cropIcon
import fr.courtillon.onimobile.ds.dustIcon
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.frameIcon
import fr.courtillon.onimobile.ds.labIcon
import fr.courtillon.onimobile.ds.measuringWindow
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.rememberWindowGrips
import fr.courtillon.onimobile.ds.reveal
import fr.courtillon.onimobile.ds.windowGrips
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Window
import kotlin.math.roundToInt

/** A tool's glyph and name. */
private fun toolIcon(e: Effect): ImageVector = when (e) {
    Effect.Base -> baseIcon(DS.ButtonStyle.icon)
    Effect.Crop -> cropIcon(DS.ButtonStyle.icon)
    Effect.Dust -> dustIcon(DS.ButtonStyle.icon)
    Effect.Lab -> labIcon(DS.ButtonStyle.icon)
    else -> frameIcon(DS.ButtonStyle.icon)
}

@Composable
private fun toolName(e: Effect): String = nameOf(e)

/** Whether tool `e` is at work: the measuring window shown, the black's point being laid, the dust under the finger, a recipe or its amount. */
private fun atWork(m: RollModel, logic: ToolsLogic, e: Effect) =
    if (e == Effect.Frame) m.windowShown else logic.open == e || (e == Effect.Lab && logic.dose != null)

/** What stands over the open control: the tools' keys, a digital photo's films' makers beside its crop, or the crop's formats. */
private enum class Over { TOOLS, FILMS, CROP }

private fun over(m: RollModel, logic: ToolsLogic): Over = if (logic.open == Effect.Crop) Over.CROP else if (triesFilms(m, logic.open)) Over.FILMS else Over.TOOLS

/**
 * The tools laid on the photo rather than on a value, over the open control: the black's point, the measuring window, the
 * crop, the dust, the laboratory. Its height stands whatever the photo offers; the makers of a digital photo's films stand
 * there while it tries them, the crop's formats while it is cropped.
 */
@Composable
internal fun Toolbar(m: RollModel, logic: ToolsLogic, films: FilmsState, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(ToolsStyle.toolbar), contentAlignment = Alignment.Center) {
        Handover(over(m, logic), align = Alignment.Center) { shown ->
            when (shown) {
                Over.CROP -> CropFormats(m)
                Over.FILMS -> Row(Modifier.padding(end = ToolsStyle.toolsEnd), verticalAlignment = Alignment.CenterVertically) {
                    FilmMakers(m, films, Modifier.weight(1f))
                    ToolKeys(m, logic, ToolsStyle.toolGap)
                }
                Over.TOOLS -> Row(
                    Modifier.semantics { isTraversalGroup = true },
                    horizontalArrangement = ToolsStyle.toolKeys,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToolKeys(m, logic, ToolsStyle.toolGap)
                    TieKey(m, picturesConversions(logic.open))
                    LookKey(m, !triesFilms(m, logic.open) && !speaks(m, logic))
                }
            }
        }
    }
}

/** The same tools on the phone's side, in one line right of the open control, the held look's key after them. */
@Composable
internal fun SideToolbar(m: RollModel, logic: ToolsLogic, modifier: Modifier = Modifier) {
    // Off the effects' column by the control's own gutter, which comes with the first key.
    val some by animateChrome(if (logic.tools.isNotEmpty() || m.lookOffer != null) 1f else 0f)
    Handover(logic.open == Effect.Crop, modifier.padding(end = ToolsStyle.sideRowGutter * some.coerceIn(0f, 1f)), Alignment.CenterEnd) { crops ->
        if (crops) CropFormats(m) else Row(
            Modifier.horizontalScroll(rememberScrollState()).semantics { isTraversalGroup = true },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolKeys(m, logic, DS.Space.none)
            LookKey(m, !speaks(m, logic))
        }
    }
}

/** The tools' keys, `gap` apart; while the dust's says what it does, it widens and the others fold away beside it. */
@Composable
private fun ToolKeys(m: RollModel, logic: ToolsLogic, gap: Dp) {
    val said = animateChrome(if (speaks(m, logic)) 1f else 0f)
    val left = { 1f - said.value }
    Row(verticalAlignment = Alignment.CenterVertically) {
        logic.tools.forEachIndexed { i, e ->
            if (i > 0) Spacer(Modifier.growing(left).width(gap))
            if (e != Effect.Dust) Box(Modifier.growing(left)) { ToolKey(m, logic, e) } else {
                val speaking by remember { derivedStateOf { said.value > 0f } }
                Box(contentAlignment = Alignment.Center) {
                    Box(Modifier.graphicsLayer { alpha = (1f - said.value * ToolsStyle.toolsFade).coerceIn(0f, 1f) }) { ToolKey(m, logic, e) }
                    if (speaking) DustPill(m, logic) { said.value }
                }
            }
        }
    }
}

/** A tool's key: a small disc holding its glyph, its name kept for a screen reader. */
@Composable
private fun ToolKey(m: RollModel, logic: ToolsLogic, e: Effect) {
    val on = atWork(m, logic, e)
    // A base still to be given is marked as a value off its rest is; one just laid no longer is, before the engine says so.
    val asked = e == Effect.Base && m.photo?.awaitingBase == true && !m.basing
    // A recipe laid is marked too: nothing in the row says it.
    val recipe = m.laboratory?.recipes?.takeIf { e == Effect.Lab && !it.atRest }?.let { c -> c.options.firstOrNull { it.key == c.chosen }?.name }
    // So is a photo healed somewhere, while its tool is down.
    val dusted = e == Effect.Dust && !on && m.dusting.marked
    val mark by fade((asked && !on) || recipe != null || dusted)
    Box(contentAlignment = Alignment.Center) {
        Box {
            Button(
                "", icon = toolIcon(e), help = toolName(e), size = ButtonSize.COMPACT, kind = ButtonKind.NEUTRAL, on = on,
                state = recipe ?: stringResource(if (on) R.string.switch_on else if (asked) R.string.tool_asked else R.string.switch_off),
            ) { logic.tooled(e) }
            Box(Modifier.align(Alignment.TopEnd).padding(ToolsStyle.toolMark).size(ToolsStyle.mark).graphicsLayer { alpha = mark }.background(DS.Colour.ink, CircleShape))
        }
    }
}

/**
 * The measuring window over the open photo while its tool shows it, `image` the photo's rect here: a side or a corner a
 * finger rests on follows it and is laid as it lifts; anywhere else, and for any swipe, the photo keeps its gestures.
 */
@Composable
internal fun WindowOver(m: RollModel, modifier: Modifier = Modifier, image: () -> Rect?) {
    val at = m.photo?.window
    val open = m.photo?.index?.toInt()
    val away = m.askedPhoto.let { it != null && it != open } || m.waiting.let { it != null && it != open }
    val stands = m.windowShown && at != null && !away && m.basePoint == null && !m.dusting.up && !m.comparing && !m.veiled
    val shown by fade(stands)
    if (at == null || (shown == 0f && !stands)) return
    val grips = rememberWindowGrips()
    val reduced = reducedMotion()
    val scope = rememberCoroutineScope()
    val paths = remember { WindowPaths() }
    var drawn by remember(open) { mutableStateOf(at) }
    // A reset or an undo glides the window to its place; the hand's own is there already.
    LaunchedEffect(at, open) {
        val from = drawn
        if (from == at || grips.grip != null) return@LaunchedEffect
        if (reduced) drawn = at else reveal { drawn = WindowGeometry.mix(from, at, it) }
        drawn = at
    }
    val place by rememberUpdatedState(image)
    val said = stringResource(R.string.window_desc, (at.width * 100).roundToInt(), (at.height * 100).roundToInt())
    val enlarge = stringResource(R.string.window_enlarge)
    val shrink = stringResource(R.string.window_shrink)
    val resetting = stringResource(R.string.window_reset)
    // Laid, the window stands where the engine holds it, unless a finger has it again.
    val lay = { to: Window ->
        drawn = to
        scope.launch {
            m.layWindow(to)
            if (grips.grip == null) m.photo?.window?.let { drawn = it }
        }
        true
    }
    val hand = if (!stands) Modifier else Modifier
        .windowGrips(
            grips, { drawn }, { place() ?: Rect.Zero }, whole = false, onDone = { lay(drawn) },
            across = { m.zoom?.fitted != false }, onHeld = { m.windowHeld = it },
        ) { drawn = it }
        .semantics {
            contentDescription = said
            customActions = listOf(
                CustomAccessibilityAction(enlarge) { lay(WindowGeometry.grown(drawn, DS.WindowStyle.nudge)) },
                CustomAccessibilityAction(shrink) { lay(WindowGeometry.grown(drawn, -DS.WindowStyle.nudge)) },
                CustomAccessibilityAction(resetting) { m.resetWindow(); true },
            )
        }
    // Its own layer, cut to the stage: zoomed, the photo runs on under the tools, the window's veil does not.
    Canvas(modifier.fillMaxSize().graphicsLayer { alpha = shown }.clipToBounds().then(hand)) {
        val photo = place() ?: return@Canvas
        measuringWindow(photo, WindowGeometry.rect(photo, drawn), paths, grips.look, greys = false)
    }
}
