package fr.courtillon.onimobile.roll

import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Film
import fr.courtillon.onimobile.R
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Idle
import uniffi.oni_mobile_ffi.Whites

/** A slider's keys as an effect of their own: its id is the slider's with this mark. */
const val KEYED = "#keys"

/** Whether the control stands at its rest. */
fun Control.atRest(): Boolean = when (this) {
    is Control.Slider -> atRest
    is Control.Choice -> atRest
    is Control.Keys -> atRest
    is Control.Field -> atRest
}

fun Control.id(): String = when (this) {
    is Control.Slider -> id
    is Control.Choice -> id
    is Control.Keys -> id
    is Control.Field -> id
}

/** The control an effect turns: a slider's keys are its slider's. */
fun controlOf(dial: String): String = dial.removeSuffix(KEYED)

/** The blocks as the phone lists them: the engine lists the film's tab first, the colour's, a photo's own, leads. */
fun ordered(blocks: List<Block>): List<Block> {
    val tabs = blocks.map { it.tab }.distinct()
    return blocks.sortedBy { -tabs.indexOf(it.tab) }
}

/** The block holding the control `dial` turns, if the engine lays it. */
fun blockOf(blocks: List<Block>, dial: String?): Block? {
    val id = dial?.let(::controlOf) ?: return null
    return blocks.firstOrNull { b -> b.controls.any { it.id() == id } }
}

/** A block's category: its tab and name, so two tabs' blocks of one name stay two. */
fun categoryKey(block: Block): String = block.tab + block.name

/** Why the control stands idle on this photo, when the engine says; none for a live control or a row of keys. */
fun Control.idleWhy(): Idle? = when (this) {
    is Control.Slider -> idleReason.takeIf { idle }
    is Control.Choice -> idleReason.takeIf { idle }
    is Control.Keys, is Control.Field -> null
}

/** One tile of the tools' carousel: a control, a slider's keys, a block idle as a whole, the film base or the colour profile. */
sealed interface Effect {
    val key: String
    /** Its category's key; none for the film base, which stands under no category. */
    val category: String?
    val block: Block?

    data class Live(override val block: Block, val control: Control) : Effect {
        override val key get() = control.id()
        override val category get() = categoryKey(block)
    }

    data class KeysOf(override val block: Block, val slider: Control.Slider) : Effect {
        override val key get() = slider.id + KEYED
        override val category get() = categoryKey(block)
    }

    data class IdleBlock(override val block: Block, val idle: Idle) : Effect {
        override val key get() = "block:" + block.tab + block.name
        override val category get() = categoryKey(block)
    }

    /** A single photo's type, colour or black and white negative or digital photo, which its picture may misread. */
    data object Kind : Effect {
        override val key get() = "kind"
        override val category: String? get() = null
        override val block: Block? get() = null
    }

    /** The black laid under a point on the photo's bare film: a tool over the photo, never in the row. */
    data object Base : Effect {
        override val key get() = "base"
        override val category: String? get() = null
        override val block: Block? get() = null
    }

    /** The measuring window shown over the photo: a tool as the black's point. */
    data object Frame : Effect {
        override val key get() = "window"
        override val category: String? get() = null
        override val block: Block? get() = null
    }

    /** The photo's dust and scratches, taken away under the finger: a tool as the black's point. */
    data object Dust : Effect {
        override val key get() = "dust"
        override val category: String? get() = null
        override val block: Block? get() = null
    }

    /** The laboratory for ruined negatives, its recipes laid on the whole photo: a tool as the black's point. */
    data object Lab : Effect {
        override val key get() = "lab"
        override val category: String? get() = null
        override val block: Block? get() = null
    }

    /** How a negative is converted, on its film or on its extremes: a roll's photos share the choice, a single photo has its own. */
    data object Conversion : Effect {
        override val key get() = "conversion"
        override val category: String? get() = null
        override val block: Block? get() = null
    }

    /** A single photo's film, the stock whose reference it stands on: its own, as no roll holds it. */
    data object Stock : Effect {
        override val key get() = "stock"
        override val category: String? get() = null
        override val block: Block? get() = null
    }

    /** The photo's geometry, in its own trailing group: Pivoter with the frame's `angle` the engine lays, or Miroir. */
    data class Geometry(val mirror: Boolean, val angle: Control.Slider? = null) : Effect {
        override val key get() = if (mirror) "geometry:mirror" else "geometry:rotate"
        override val category get() = "geometry"
        override val block: Block? get() = null
    }
}

/**
 * The carousel's tiles, `blocks` in their order: a single photo's type first where `kind`, the conversion where
 * `conversion`, a single photo's film where `stock`, then each photo block's controls (the roll's own are left out), a slider's keys after it where `sibling` says; a block
 * idle for one reason is one tile; Pivoter and Miroir last where `geometry`.
 */
fun effects(blocks: List<Block>, geometry: Boolean = false, conversion: Boolean = false, stock: Boolean = false, kind: Boolean = false, sibling: (Control.Slider) -> Boolean = { false }): List<Effect> = buildList {
    if (kind) add(Effect.Kind)
    if (conversion) add(Effect.Conversion)
    if (stock) add(Effect.Stock)
    for (b in blocks) {
        if (b.controls.isEmpty() || b.roll || b.frame || b.laboratory) continue
        val whys = b.controls.map { it.idleWhy() }
        val first = whys.first()
        if (first != null && whys.all { it == first }) {
            add(Effect.IdleBlock(b, first))
            continue
        }
        for (c in b.controls) {
            add(Effect.Live(b, c))
            if (c is Control.Slider && c.keys.isNotEmpty() && sibling(c)) add(Effect.KeysOf(b, c))
        }
    }
    if (geometry && isNotEmpty()) {
        val angle = blocks.filter { it.frame }.flatMap { it.controls }.firstNotNullOfOrNull { it as? Control.Slider }
        add(Effect.Geometry(mirror = false, angle = angle))
        add(Effect.Geometry(mirror = true))
    }
}

/** The two values the effect lays as one square, which opens taller than the row; none for any other. */
val Effect.field: Control.Field? get() = (this as? Effect.Live)?.control as? Control.Field

/** Whether the effect leads the row, set apart from the photo's own: a single photo's type, the conversion, its film. */
val Effect.rollWide: Boolean get() = this is Effect.Kind || this is Effect.Conversion || this is Effect.Stock

/** Whether the effect is a tool laid on the photo, never a tile of the row. */
val Effect.tool: Boolean get() = this is Effect.Base || this is Effect.Frame || this is Effect.Dust || this is Effect.Lab

/** Whether effect `e` holds control `id`: its own, its keys', or one of its idle block's. */
fun Effect.holds(id: String): Boolean = when (this) {
    is Effect.Live -> control.id() == id
    is Effect.KeysOf -> slider.id == id
    is Effect.IdleBlock -> block.controls.any { it.id() == id }
    is Effect.Geometry -> angle?.id == id
    Effect.Kind, Effect.Base, Effect.Frame, Effect.Dust, Effect.Lab, Effect.Conversion, Effect.Stock -> false
}

/**
 * The effect open: `dial` itself, else the tile holding its control, else the last one opened in its block
 * (`dialBlock`, as last seen) by `lastIn`, else that block's first, else the first of all; -1 with none.
 */
fun openOf(effects: List<Effect>, dial: String?, dialBlock: String?, lastIn: Map<String, String>): Int {
    if (effects.isEmpty()) return -1
    if (dial != null) {
        effects.indexOfFirst { it.key == dial }.takeIf { it >= 0 }?.let { return it }
        val id = controlOf(dial)
        effects.indexOfFirst { it.holds(id) }.takeIf { it >= 0 }?.let { return it }
    }
    val category = dialBlock?.let { name -> effects.firstOrNull { it.block?.name == name }?.category }
    if (category != null) {
        lastIn[category]?.let { last -> effects.indexOfFirst { it.key == last }.takeIf { it >= 0 }?.let { return it } }
        return effects.indexOfFirst { it.category == category }
    }
    return effects.indexOfFirst { !it.rollWide }.takeIf { it >= 0 } ?: 0
}

/** What a control holds, in words: a slider's lean and readout, the option chosen, the key pressed. */
fun valueOf(control: Control, byHand: String): String? = when (control) {
    is Control.Slider -> said(control.readout)
    is Control.Choice -> control.options.firstOrNull { it.key == control.chosen }?.name
    is Control.Keys -> control.keys.firstOrNull { it.pressed }?.label ?: byHand
    is Control.Field -> (listOf(control.across, control.up).map { "${it.label} ${said(it.readout)}" } + listOfNotNull(control.keys.firstOrNull { it.pressed }?.label)).joinToString(", ")
}

/** A readout as it is said: its lean, its signed figure and its unit. */
private fun said(r: uniffi.oni_mobile_ffi.Readout): String = listOfNotNull(r.lean, r.value + (if (r.spaced) "\u202F" else "") + r.unit).joinToString(" ")

/** A readout's figure as a number, its locale's comma, minus and plus read; none for a value that is no number. */
fun figureOf(r: uniffi.oni_mobile_ffi.Readout): Double? =
    r.value.replace('\u2212', '-').replace(',', '.').filter { it.isDigit() || it == '-' || it == '.' }.toDoubleOrNull()

/** One step of a readout as it is shown: a unit of its last decimal place. */
fun stepOf(r: uniffi.oni_mobile_ffi.Readout): Double {
    val places = r.value.substringAfterLast(',', "").ifEmpty { r.value.substringAfterLast('.', "") }.count { it.isDigit() }
    return Math.pow(10.0, -places.toDouble())
}

/** A single photo's types, in its Type tabs' order. */
val KINDS = listOf(Film.COLOUR, Film.MONOCHROME, Film.DIGITAL)

/** Type `f`'s short name, as its tab reads it. */
fun kindName(f: Film): Int = when (f) {
    Film.COLOUR -> R.string.film_colour
    Film.MONOCHROME -> R.string.film_bw
    Film.DIGITAL -> R.string.film_digital
}

/** Conversion `w`'s name: the film's own proportions, a reading of the photo's own whites, or each colour's own extremes. */
fun conversionName(w: Whites): Int = when (w) {
    Whites.FILM -> R.string.conversion_film
    Whites.EXTREMES -> R.string.conversion_extremes
    Whites.CAMPS -> R.string.conversion_camps
    Whites.REGARDS -> R.string.conversion_regards
    Whites.JURY -> R.string.conversion_jury
    Whites.STRAIGHTENED -> R.string.conversion_straightened
}
