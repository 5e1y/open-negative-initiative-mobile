package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.min
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.fitted
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.rememberPocketArt
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** Whether the system's splash still hides the screen: nothing starts to move under it. */
internal val LocalCovered = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }

/**
 * The app opened again on the photo it was left on: its roll's pocket comes up from under the screen, the photo leaves it
 * for its place in the editor, and the editor comes in around it. The engine opens the roll meanwhile.
 */
@Stable
internal class Return(private val photo: Int, private val landed: () -> Unit) {
    private var pouring: Pouring? = null
    /** The frame last drawn: what moves reads it as it is drawn. */
    private var frame by mutableIntStateOf(0)
    private var hurried = false
    private var told = false
    var over by mutableStateOf(false)
        private set

    /** Whether the photo is still on its way, the editor unseen under it. */
    val covers: Boolean get() = !over && frame.let { pouring?.landed(0) != true }

    /** Cut short: the photo is at its place at once, the pocket, if there is one yet, fading. */
    fun hurry() {
        if (over) return
        hurried = true
        if (pouring == null) end()
    }

    /** Whether the screen went on without it: Home, the grid, another photo. */
    fun left(m: RollModel) = m.step != Step.EDITOR || m.grid || m.onStage() != photo

    /** The whole way, from the pocket under the screen to the pocket gone. */
    suspend fun run(m: RollModel, cast: PocketCast, pile: List<Int>, window: Size, density: Float, place: () -> Rect?) {
        if (over) return
        val under = Rect(Offset((window.width - cast.wide) / 2, window.height), Size(cast.wide, cast.wide))
        val pour = Pouring(cast, under, window, density, opened = 1f, Tilt(), pile.map { m.standIn(it)?.let(::Picture) }, behind = null, reduced = false, veils = false)
        pouring = pour
        var was = withFrameNanos { it }
        while (!pour.over) {
            val now = withFrameNanos { it }
            val dt = (now - was) / 1e9f
            was = now
            if (hurried) pour.leave()
            if (pour.places.isEmpty()) place()?.let { pour.laid(listOf(Place(0, photo, it)), pile) }
            pour.step(dt, m::standIn, { it in m.failed }, head = null)
            if (pour.landed(0)) land()
            frame++
        }
        end()
    }

    /** The photo at its place, told once. */
    private fun land() {
        if (!told) landed()
        told = true
    }

    private fun end() {
        land()
        over = true
    }

    /** Read by what draws, so it draws anew each frame. */
    fun seen(): Pouring? = frame.let { pouring }
}

/** The return laid over the editor, gone once it is over; none but at a launch that lands on a roll's photo. */
@Composable
internal fun ReturnLayer(m: RollModel, gf: GridFlight) {
    val still = reducedMotion()
    val covered = LocalCovered.current
    val back = remember(m) { m.returning().takeUnless { still }?.let { Return(it, gf::cameBack) }?.also { gf.comingBack() } }
    if (back == null || back.over) return
    val path = remember { m.folder }.orEmpty()
    LaunchedEffect(back) {
        snapshotFlow { back.left(m) }.first { it }
        back.hurry()
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(back) {
            awaitEachGesture {
                awaitFirstDown().consume()
                back.hurry()
            }
        },
    ) {
        val wide = min(maxWidth - gutter() * 2, PileStyle.mostCell)
        val pocket = rollPocket(m, path, wide)
        val density = LocalDensity.current
        val window = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        var origin by remember { mutableStateOf(Offset.Zero) }
        val recipe = with(density) { pocket.recipe(wide.roundToPx(), fontScale) }
        // Its sticker is cut off the main thread: waited for a moment, then done without.
        var ready by remember { mutableStateOf(false) }
        LaunchedEffect(pocket.sticker != null) {
            if (pocket.sticker == null) delay(DS.Motion.waitMs)
            ready = true
        }
        val art = if (ready) rememberPocketArt(recipe) else null
        LaunchedEffect(art != null) {
            if (art == null) return@LaunchedEffect
            snapshotFlow { covered.value }.first { !it }
            val pile = (listOf(m.onStage()) + m.pile()).filterNotNull().distinct().take(PocketStyle.prints)
            back.run(m, PocketCast(art, pocket.sticker, recipe.wide.toFloat()), pile, window, density.density, { m.placeOf(gf.stageAt) })
        }
        Spacer(
            Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }.drawBehind {
                val pouring = back.seen()
                if (back.covers) drawRect(DS.Colour.ground)
                pouring?.run { draw(origin) }
            },
        )
    }
}

/** Where the photo waited for lies in `stage`, in the root: as the engine lays it, else its picture fitted; none before either is known. */
private fun RollModel.placeOf(stage: Rect): Rect? {
    val i = onStage() ?: return null
    displayed?.takeIf { it.fitted }?.photo?.rect()?.takeUnless { it.isEmpty }?.let { return it }
    val picture = standIn(i) ?: return null
    return stage.takeUnless { it.isEmpty }?.let { fitted(it, picture.width.toFloat() / picture.height) }
}
