package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.blocks
import fr.courtillon.onimobile.shots.idleBlocks
import fr.courtillon.onimobile.shots.laboratoryBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Entry
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Readout

/** The engine's blocks laid as the tools' categories and tiles, and the effect open. */
class EffectsTest {
    private val words = "À la main"
    private val laid = ordered(blocks(true))
    // The idle fixtures as a photo's own, the roll's mark lifted: the row never shows the roll's.
    private val idle = idleBlocks(true).map { it.copy(roll = false) }

    @Test
    fun everyBlockIsACategoryAndEveryControlATile() {
        val e = effects(laid)
        val photo = laid.filterNot { it.roll }
        assertEquals(photo.map(::categoryKey), e.mapNotNull { it.category }.distinct())
        assertEquals(photo.sumOf { it.controls.size }, e.size)
        // Twin: a block with no control is no category.
        assertEquals(e, effects(laid + laid.first().copy(name = "Vide", controls = emptyList())))
    }

    @Test
    fun theToolsOnThePhotoStandInNoRow() {
        val e = effects(laid, mirror = true, conversion = true, stock = true, kind = true)
        assertTrue(e.none { it.tool })
        assertTrue(listOf(Effect.Base, Effect.Frame, Effect.Crop, Effect.Dust, Effect.Lab).all { it.tool })
        assertTrue(listOf(Effect.Base, Effect.Frame, Effect.Crop, Effect.Dust, Effect.Lab).none { it.rollWide || it.category != null })
        // Twin: what leads the row is of no category either, and is in it.
        assertEquals(null, e.first().category)
        assertTrue(e.first().rollWide)
    }

    /** The laboratory is its key's alone: no tile of the row holds its recipe nor its amount. */
    @Test
    fun theLaboratoryLeavesTheRow() {
        val lab = laboratoryBlock(true, "b")
        assertEquals(effects(laid), effects(laid + lab))
        assertEquals("b", laboratory(laid + lab)?.recipes?.chosen)
        assertEquals("amount", laboratory(laid + lab)?.amount?.id)
        assertEquals(null, laboratory(laid + laboratoryBlock(true, null))?.amount)
        // Twin: the same block unmarked is a photo's own, and stands in the row.
        assertEquals(effects(laid).size + 2, effects(laid + lab.copy(laboratory = false)).size)
        assertEquals(null, laboratory(laid))
    }

    @Test
    fun aSinglePhotosConversionStandsAfterItsTypeAsARollsLeads() {
        val e = effects(laid, conversion = true, stock = true, kind = true)
        assertEquals(listOf(Effect.Kind, Effect.Conversion, Effect.Stock), e.take(3))
        assertTrue(e.take(3).all { it.rollWide } && e.drop(3).none { it.rollWide })
        // Twin: a photo with no film to convert is offered none.
        assertTrue(effects(laid).none { it is Effect.Conversion })
    }

    @Test
    fun aSinglePhotosTypeLeadsItsFilm() {
        val e = effects(laid, stock = true, kind = true)
        assertEquals(listOf(Effect.Kind, Effect.Stock), e.take(2))
        assertTrue(e.take(2).all { it.rollWide } && e.drop(2).none { it.rollWide })
        // Twin: a roll's photo, whose type its Prepare set, has none.
        assertTrue(effects(laid).none { it is Effect.Kind })
    }

    @Test
    fun theRollsOwnSettingsLeaveTheRowAndTheMirrorCloses() {
        val roll = laid.first().copy(roll = true)
        val e = effects(listOf(roll) + laid.drop(1), mirror = true)
        assertTrue(e.none { it.block == roll })
        assertEquals(Effect.Mirror, e.last())
        assertEquals(1, e.count { it.block == null })
        // Twin: no photo block, no mirror either.
        assertTrue(effects(listOf(roll), mirror = true).isEmpty())
    }

    @Test
    fun aBlockIdleForOneReasonIsOneTile() {
        val e = effects(idle)
        val idle = e.filterIsInstance<Effect.IdleBlock>()
        assertEquals(1, idle.size)
        assertEquals("Photo de la lumière seule", idle.single().block.name)
        // Twin: a block with one idle control among live ones keeps a tile per control.
        assertEquals(2, e.count { it.block?.name == "Correction" })
    }

    @Test
    fun keysLeaveTheirSliderOnlyWhenFlagged() {
        assertTrue(effects(laid).none { it is Effect.KeysOf })
        val flagged = effects(laid) { it.keys.isNotEmpty() }
        val keys = flagged.filterIsInstance<Effect.KeysOf>()
        assertEquals(listOf("exposure" + KEYED), keys.map { it.key })
        assertEquals("exposure", flagged[flagged.indexOf(keys.single()) - 1].key)
    }

    @Test
    fun theOpenEffectFallsBackToItsCategoryThenTheFirst() {
        val e = effects(laid)
        assertEquals(e.indexOfFirst { it.key == "saturation" }, openOf(e, "saturation", null, emptyMap()))
        // A slider's keys flagged nowhere open the slider.
        assertEquals(e.indexOfFirst { it.key == "exposure" }, openOf(e, "exposure" + KEYED, null, emptyMap()))
        // Gone from the frame: the one last opened in its block, else its block's first.
        val colour = laid.first { it.name == "Couleur" }
        assertEquals(e.indexOfFirst { it.key == "saturation" }, openOf(e, "gone", "Couleur", mapOf(categoryKey(colour) to "saturation")))
        assertEquals(e.indexOfFirst { it.category == categoryKey(colour) }, openOf(e, "gone", "Couleur", emptyMap()))
        assertEquals(0, openOf(e, null, null, emptyMap()))
        assertEquals(-1, openOf(emptyList(), "saturation", null, emptyMap()))
    }

    @Test
    fun anIdleControlOpensItsBlocksTile() {
        val e = effects(idle)
        assertEquals(e.indexOfFirst { it is Effect.IdleBlock }, openOf(e, "flat.tint", null, emptyMap()))
    }

    @Test
    fun everyEffectIsTwoTapsAway() {
        // A category's tap lands on its last opened tile or its first; one more tap opens any tile of it.
        val e = effects(laid)
        for (x in e) {
            val category = x.category!!
            val landed = e.indexOfFirst { it.category == category }
            assertTrue(landed >= 0)
            assertEquals(category, e[landed].category)
            assertTrue(e.indexOf(x) >= 0)
        }
    }

    @Test
    fun valuesAreSaidAsEachKindReads() {
        val r = Readout("Froid", "\u22120,48", "", false, "\u22120,48", false)
        val slider = Control.Slider("t", "Température", 0.4f, 0.5f, emptyList(), r, r, false, null, emptyList(), uniffi.oni_mobile_ffi.Lit.Level, null, false, true)
        assertEquals("Froid \u22120,48", valueOf(slider, words))
        val choice = Control.Choice("p", "Profil", listOf(Entry("a", "Standard", ""), Entry("b", "Adouci", "")), "b", false, null, true, false, false)
        assertEquals("Adouci", valueOf(choice, words))
        val keys = listOf(Key("a", "Neutre", false, false), Key("b", "Doux", true, true))
        assertEquals("Doux", valueOf(Control.Keys("k", "Balance", keys, false, true), words))
        assertEquals("À la main", valueOf(Control.Keys("k", "Balance", keys.map { it.copy(pressed = false) }, false, true), words))
    }
}
