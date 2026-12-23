package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketColours
import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketRecipe
import fr.courtillon.onimobile.ds.PocketSticker
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.roll.PileFacts
import fr.courtillon.onimobile.roll.Promise
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.promise
import java.io.File
import uniffi.oni_mobile_ffi.Film

/** What a roll's pocket is, whatever screen it stands on: its look, its film's colours (its paper bare without), its label, its sticker. */
@Immutable
internal data class RollPocket(val look: PocketLook, val name: String, val count: String?, val film: PocketColours? = null, val sticker: PocketSticker? = null) {
    /** What it is made from, `wide` pixels across. */
    fun recipe(wide: Int, fontScale: Float) = PocketRecipe(look, film, name, count, wide, fontScale)
}

/** The pocket of a Home with no roll: no name, on the colour negative's own canister. */
@Composable
internal fun noRollPocket(wide: Dp): RollPocket = RollPocket(PocketLook.PLAIN, "", null).wearing(FilmWorn(null, null), wide)

/** The film a pocket wears: its stock, else its kind's generic. */
@Immutable
internal data class FilmWorn(val stock: String?, val film: Film?)

/**
 * Roll `path`'s pocket (owner, 2026-12-22): the one place every screen has it from, so it is the same on all of them. It
 * wears the film its roll is kept with, bare paper while there is none; `wide` and `until` as in `wearing`.
 */
@Composable
internal fun rollPocket(m: RollModel, path: String, wide: Dp, until: PocketSticker? = null): RollPocket = barePocket(m, path).wearing(filmOf(m, path, pileFacts(m, path)), wide, until)

/** Roll `path`'s pocket as `rollPocket` will give it once its sticker is cut, that sticker made meanwhile. */
internal suspend fun rollPocketAhead(m: RollModel, path: String, wide: Dp, source: CanisterSource, density: Density): RollPocket {
    val film = filmOf(m, path, factsOf(m, path))
    return barePocket(m, path).worn(film, film?.let { stickerMade(source, it.stock, it.film, wide, density) })
}

/** Roll `path` as it is open now, ahead of what is kept of it; none while it opens, its photos still the last roll's. */
private fun live(m: RollModel, path: String) = m.roll?.takeIf { path == m.folder && m.opening == null }

/** Roll `path`'s pocket before any film: its look, its name, its photos but the flat-field. */
internal fun barePocket(m: RollModel, path: String): RollPocket {
    val count = live(m, path)?.photos?.indices?.count { it != m.flat } ?: m.meta(path)?.count
    return RollPocket(m.looks.of(path), File(path).name, count?.takeIf { it > 0 }?.toString())
}

/** This pocket wearing `film`, bare without one, its sticker cut for a pocket `wide`; `until` is the one worn before that is ready. */
@Composable
internal fun RollPocket.wearing(film: FilmWorn?, wide: Dp, until: PocketSticker? = null): RollPocket {
    return worn(film, film?.let { rememberSticker(it.stock, it.film, wide) ?: until })
}

private fun RollPocket.worn(film: FilmWorn?, sticker: PocketSticker?) = copy(film = film?.let { sticker?.colours ?: PocketStyle.plain }, sticker = sticker)

/** The film roll `path` was laid on; none while it is still to prepare and no stock was chosen for it. */
private fun filmOf(m: RollModel, path: String, facts: PileFacts?): FilmWorn? {
    // The single photos are no roll: their film is the open photo's.
    if (path == m.apart) return FilmWorn(m.stock, m.film)
    live(m, path)?.takeIf { it.prepared.any { done -> done } }?.let { return FilmWorn(it.stock, it.film) }
    return if (promise(m.meta(path)) == Promise.PREPARE && facts?.stock == null) null else FilmWorn(facts?.stock, facts?.film)
}

/** The shape of the open roll's pocket, which its head's height follows; a plain one before there is a roll. */
internal fun RollModel.headShape(): PocketShape = folder?.let { looks.of(it).shape } ?: PocketShape.NOTCH
