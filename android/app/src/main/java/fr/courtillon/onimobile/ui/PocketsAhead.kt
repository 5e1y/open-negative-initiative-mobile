package fr.courtillon.onimobile.ui

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.ds.PocketRecipe
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.letPocketsGo
import fr.courtillon.onimobile.ds.rememberPocketDrafter
import fr.courtillon.onimobile.ds.rememberPocketMaker
import fr.courtillon.onimobile.ds.rememberSpineMaker
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

/** The rolls that stand or are about to, from the first to the last, and how many pixels wide their pockets are laid. */
internal data class Sight(val first: Int, val last: Int, val wide: Int)

/**
 * The other rolls among `n`, in the order a scroll may reach them: the nearest first, the side it is going to
 * before the other.
 */
internal fun ahead(sight: Sight, n: Int, back: Boolean): List<Int> = (1..n).flatMap { far ->
    val (after, before) = sight.last + far to sight.first - far
    if (back) listOf(before, after) else listOf(after, before)
}.filter { it in 0 until n }

/**
 * Every roll's pocket made before it comes in sight, so none appears late: the next ones whole with their prints, then
 * a draft of each of the others, which a scroll however fast finds ready. On a `shelf`, where a roll is its spine alone until
 * it is near the middle, every spine comes first. It rests while Home is not the screen in use.
 */
@Composable
internal fun PocketsAhead(m: RollModel, rolls: List<String>, grid: LazyGridState, cell: Dp, shelf: Shelf? = null) {
    // A shot draws one frame: nothing comes after it.
    if (LocalInspectionMode.current) return
    val context = LocalContext.current.applicationContext
    val density = LocalDensity.current
    val source = LocalCanisters.current
    val (whole, draft) = rememberPocketMaker() to rememberPocketDrafter()
    val spine = rememberSpineMaker()
    val here = m.step == Step.HOME
    LaunchedEffect(m, rolls, grid, shelf, cell, density, source, here, m.covered) {
        if (!here) return@LaunchedEffect
        val at = rolls.withIndex().associate { (i, path) -> path to i }
        var was = 0
        snapshotFlow {
            val seen = grid.layoutInfo.visibleItemsInfo.mapNotNull { item -> at[item.key]?.takeIf { shelf?.near(it) ?: true }?.let { it to item.size.width } }
            if (seen.isEmpty()) null else Sight(seen.first().first, seen.last().first, seen.first().second)
        }.filterNotNull().distinctUntilChanged().collectLatest { sight ->
            val order = ahead(sight, rolls.size, back = sight.first < was).map { rolls[it] }
            was = sight.first
            suspend fun said(path: String) = rollPocketAhead(m, path, cell, source, density).let { it to it.recipe(sight.wide, density.fontScale) }
            suspend fun drafted(path: String, share: Float): PocketRecipe {
                val (pocket, recipe) = said(path)
                draft(recipe)
                coverRead(context, path, (density.printSide(cell, pocket.look) * share).toInt())
                return recipe
            }
            if (shelf != null) order.take(PocketStyle.aheadWhole + PocketStyle.aheadDrafts).forEach { spine(said(it).second) }
            order.take(PocketStyle.aheadWhole).map { drafted(it, 1f) }.forEach { whole(it) }
            order.drop(PocketStyle.aheadWhole).take(PocketStyle.aheadDrafts).forEach { drafted(it, PocketStyle.draft) }
        }
    }
    DisposableEffect(context) {
        val freed = object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                if (level < ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) return
                letPocketsGo()
                letCoversGo()
            }

            override fun onConfigurationChanged(newConfig: Configuration) {}

            override fun onLowMemory() {}
        }
        context.registerComponentCallbacks(freed)
        onDispose { context.unregisterComponentCallbacks(freed) }
    }
}
