package fr.courtillon.onimobile.roll

import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control

/** A slider's keys as a dial of their own: its id is the slider's with this mark. */
const val KEYED = "#keys"

/** Whether the control stands at its rest. */
fun Control.atRest(): Boolean = when (this) {
    is Control.Slider -> atRest
    is Control.Choice -> atRest
    is Control.Switch -> atRest
    is Control.Keys -> atRest
}

fun Control.id(): String = when (this) {
    is Control.Slider -> id
    is Control.Choice -> id
    is Control.Switch -> id
    is Control.Keys -> id
}

/** The panel's control a dial turns: a slider's keys are its slider's row. */
fun controlOf(dial: String): String = dial.removeSuffix(KEYED)

/** The panel's blocks as the phone lists them: the engine lists the film's tab first, the colour's, a photo's own, leads. */
fun ordered(blocks: List<Block>): List<Block> {
    val tabs = blocks.map { it.tab }.distinct()
    return blocks.sortedBy { -tabs.indexOf(it.tab) }
}

/** One row of the panel's list: a block's head, or one control of an open block, its keys within it. */
sealed interface PanelItem {
    val block: Block

    data class Head(override val block: Block) : PanelItem
    data class Row(override val block: Block, val control: Control) : PanelItem
}

/** The panel laid flat, `blocks` in their order: each block's head, then its controls unless it is `folded`. */
fun panelItems(blocks: List<Block>, folded: Set<String>): List<PanelItem> = blocks.flatMap { b ->
    listOf<PanelItem>(PanelItem.Head(b)) + if (b.name in folded) emptyList() else b.controls.map { PanelItem.Row(b, it) }
}

/** The block holding the control `dial` turns, if the panel lays it. */
fun blockOf(blocks: List<Block>, dial: String?): Block? {
    val id = dial?.let(::controlOf) ?: return null
    return blocks.firstOrNull { b -> b.controls.any { it.id() == id } }
}

/**
 * Where the panel opens for the row the hand left lit: that control's row, else the head of the block it lay in
 * (`block`, as last seen) when the control is gone from it, else none; `cued` only on the row itself.
 */
data class LitRow(val index: Int, val cued: Boolean)

fun litOf(items: List<PanelItem>, dial: String?, block: String?): LitRow? {
    val id = dial?.let(::controlOf)
    val row = items.indexOfFirst { it is PanelItem.Row && it.control.id() == id }
    if (id != null && row >= 0) return LitRow(row, cued = true)
    val head = items.indexOfFirst { it is PanelItem.Head && it.block.name == block }
    return if (block != null && head >= 0) LitRow(head, cued = false) else null
}

/** A readout's figure as a number, its locale's comma, minus and plus read; none for a value that is no number. */
fun figureOf(r: uniffi.oni_mobile_ffi.Readout): Double? =
    r.value.replace('\u2212', '-').replace(',', '.').filter { it.isDigit() || it == '-' || it == '.' }.toDoubleOrNull()

/** One step of a readout as it is shown: a unit of its last decimal place. */
fun stepOf(r: uniffi.oni_mobile_ffi.Readout): Double {
    val places = r.value.substringAfterLast(',', "").ifEmpty { r.value.substringAfterLast('.', "") }.count { it.isDigit() }
    return Math.pow(10.0, -places.toDouble())
}
