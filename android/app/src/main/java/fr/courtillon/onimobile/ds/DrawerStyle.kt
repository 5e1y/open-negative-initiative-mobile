package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The films of Prepare (owner, 2026-12-24, « Tranches »): one drawer a maker in its own colour, lying under the roll's
 * spine as the rolls lie on Home, each opened on its canisters.
 */
object DrawerStyle {
    /** A closed drawer, the gap to the next, the sides they keep, their corner. */
    val tall = 54.dp
    val gap = 3.dp
    /** Around the line said when a search finds no film. */
    val said = DS.Space.s
    val side = DS.Space.sm
    val corner = 3.dp
    /** Its maker's name from its start, in the pockets' own face. */
    val nameAt = DS.Space.m
    val name = DS.Type.pocket.copy(fontSize = 20.sp, lineHeight = 24.sp)
    /** The few canisters a closed one shows at its end. */
    const val few = 4
    val can = 32.dp
    /** Open: its canisters, how many across, and the air round them. */
    val canister = 60.dp
    val cell = 80.dp
    val inner = DS.Space.xs
    val foot = DS.Space.s
    /** The chosen film's ground, in the drawer's own ink. */
    const val chosen = 0.16f
    /** The air under the roll's spine, over the first drawer, and under the last. */
    val under = DS.Space.sm
    val last = DS.Space.m

    /** How long the list follows a drawer as it unrolls. */
    const val followMs = 700L

    /** They come up from `rises` lower, each this share of the way after the one over it, and leave the other way round. */
    const val comesMs = 560
    const val leavesMs = 340
    val rises = 140.dp
    const val apart = 0.035f
    const val comes = 0.62f
    const val shows = 0.26f

    /** The makers whose colour is their own whatever the film; any other takes its first film's. */
    val makers = mapOf("Kodak" to Color(0xFFF0B748), "Fujifilm" to Color(0xFF2F7D48))
    private val sheen = arrayOf(0f to Color(0x26FFFFFF), 0.4f to Color(0x00FFFFFF), 0.6f to Color(0x00000000), 1f to Color(0x33000000))

    /** A drawer's body in `face`, lit from its start as a spine is; one with no maker's colour is flat. */
    fun Modifier.drawer(face: Color?): Modifier {
        val cut = clip(RoundedCornerShape(corner))
        return if (face == null) cut.background(DS.Colour.surface)
        else cut.background(face).background(Brush.linearGradient(*sheen, start = Offset.Zero, end = Offset(Float.POSITIVE_INFINITY, 0f)))
    }

    /** What is written on `face`. */
    fun ink(face: Color?): Color = if (face == null) DS.Colour.ink else inkOn(face)
}
