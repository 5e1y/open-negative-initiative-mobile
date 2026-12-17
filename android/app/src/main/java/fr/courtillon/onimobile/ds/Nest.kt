package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/** The shape a child lies in: its corner and the padding between its edge and the child's. */
@Immutable
data class Outer(val corner: Dp, val pad: Dp)

/** The shape round what is composed here; a screen is square to the glass, with no pad. */
val LocalOuter = staticCompositionLocalOf { Outer(DS.Corner.none, DS.Corner.none) }

/** The corner concentric inside the shape round it (`Nest`): never written, always its parent's less the padding. */
@Composable
@ReadOnlyComposable
fun DS.Corner.inner(): Dp = LocalOuter.current.let { inner(it.corner, it.pad) }

/**
 * The content of a shape of `corner` (drawn by `modifier`), padded `pad`: what it holds is told both, so it rounds
 * concentric with `Corner.inner`.
 */
@Composable
fun Nest(corner: Dp, pad: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.padding(pad), propagateMinConstraints = true) { Nested(corner, pad, content) }
}

/** Composes `content` inside a shape of `corner` whose sides it keeps `pad` from by other means (a sheet's gutters). */
@Composable
internal fun Nested(corner: Dp, pad: Dp, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalOuter provides Outer(corner, pad), content = content)
}
