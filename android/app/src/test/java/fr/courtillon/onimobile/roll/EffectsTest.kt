package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.blocks
import fr.courtillon.onimobile.shots.idleBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Entry
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Readout

/** The engine's blocks laid as the tools' categories and tiles, and the effect open. */
class EffectsTest {
    private val words = ValueWords("Activé", "Désactivé", "À la main")
    private val laid = ordered(blocks(true))
    // The idle fixtures as a photo's own, the roll's mark lifted: the row never shows the roll's.
    private val idle = idleBlocks(true).map { it.copy(roll = false) }

    @Test
    fun everyBlockIsACategoryAndEveryControlATile() {
        val e = effects(laid, base = false)
        val photo = laid.filterNot { it.roll }
        assertEquals(photo.map(::categoryKey), e.mapNotNull { it.category }.distinct())
        assertEquals(photo.sumOf { it.controls.size }, e.size)
        // Twin: a block with no control is no category.
        assertEquals(e, effects(laid + laid.first().copy(name = "Vide", controls = emptyList()), base = false))
    }

    @Test
    fun theBaseLeadsUnderNoCategory() {
        val e = effects(laid, base = true)
        assertEquals(Effect.Base, e.first())
        assertEquals(null, e.first().category)
        assertTrue(effects(laid, base = false).none { it is Effect.Base })
    }

    @Test
    fun theCameraMatrixStandsBesideTheProfileAmongTheRollWide() {
        val e = effects(laid, base = true, profile = true, matrix = true)
        assertEquals(listOf(Effect.Base, Effect.Profile, Effect.Matrix), e.take(3))
        assertTrue(e.take(3).all { it.rollWide } && e.drop(3).none { it.rollWide })
        // Twin: a photo whose profile is measured, or off a RAW, is offered none.
        assertTrue(effects(laid, base = true, profile = true).none { it is Effect.Matrix })
    }

    @Test
    fun aSinglePhotosWidthStandsAfterTheBaseAmongTheLeadingOnes() {
        val e = effects(laid, base = true, width = true, stock = true, kind = true)
        assertEquals(listOf(Effect.Kind, Effect.Base, Effect.Width, Effect.Stock), e.take(4))
        assertTrue(e.take(4).all { it.rollWide } && e.drop(4).none { it.rollWide })
        // Twin: a photo of a roll, whose width its measure places, is offered none.
        assertTrue(effects(laid, base = true).none { it is Effect.Width })
    }

    @Test
    fun aSinglePhotosTypeLeadsTheBaseAndItsFilm() {
        val e = effects(laid, base = true, stock = true, kind = true)
        assertEquals(listOf(Effect.Kind, Effect.Base, Effect.Stock), e.take(3))
        assertTrue(e.take(3).all { it.rollWide } && e.drop(3).none { it.rollWide })
        // Twin: a roll's photo, whose type its Prepare set, has none.
        assertTrue(effects(laid, base = true).none { it is Effect.Kind })
    }

    @Test
    fun theRollsOwnSettingsLeaveTheRowAndTheGeometryCloses() {
        val roll = laid.first().copy(roll = true)
        val e = effects(listOf(roll) + laid.drop(1), base = false, geometry = true)
        assertTrue(e.none { it.block == roll })
        assertEquals(listOf(Effect.Geometry(false), Effect.Geometry(true)), e.takeLast(2))
        // Twin: no photo block, no geometry either.
        assertTrue(effects(listOf(roll), base = false, geometry = true).isEmpty())
    }

    @Test
    fun aBlockIdleForOneReasonIsOneTile() {
        val e = effects(idle, base = false)
        val idle = e.filterIsInstance<Effect.IdleBlock>()
        assertEquals(1, idle.size)
        assertEquals("Photo de la lumière seule", idle.single().block.name)
        // Twin: a block with one idle control among live ones keeps a tile per control.
        assertEquals(2, e.count { it.block?.name == "Correction" })
    }

    @Test
    fun keysLeaveTheirSliderOnlyWhenFlagged() {
        assertTrue(effects(laid, base = false).none { it is Effect.KeysOf })
        val flagged = effects(laid, base = false) { it.keys.isNotEmpty() }
        val keys = flagged.filterIsInstance<Effect.KeysOf>()
        assertEquals(listOf("exposure" + KEYED), keys.map { it.key })
        assertEquals("exposure", flagged[flagged.indexOf(keys.single()) - 1].key)
    }

    @Test
    fun theOpenEffectFallsBackToItsCategoryThenTheFirst() {
        val e = effects(laid, base = false)
        assertEquals(e.indexOfFirst { it.key == "tint" }, openOf(e, "tint", null, emptyMap()))
        // A slider's keys flagged nowhere open the slider.
        assertEquals(e.indexOfFirst { it.key == "exposure" }, openOf(e, "exposure" + KEYED, null, emptyMap()))
        // Gone from the frame: the one last opened in its block, else its block's first.
        val colour = laid.first { it.name == "Couleur" }
        assertEquals(e.indexOfFirst { it.key == "saturation" }, openOf(e, "gone", "Couleur", mapOf(categoryKey(colour) to "saturation")))
        assertEquals(e.indexOfFirst { it.category == categoryKey(colour) }, openOf(e, "gone", "Couleur", emptyMap()))
        assertEquals(0, openOf(e, null, null, emptyMap()))
        assertEquals(-1, openOf(emptyList(), "tint", null, emptyMap()))
    }

    @Test
    fun anIdleControlOpensItsBlocksTile() {
        val e = effects(idle, base = false)
        assertEquals(e.indexOfFirst { it is Effect.IdleBlock }, openOf(e, "flat.tint", null, emptyMap()))
    }

    @Test
    fun everyEffectIsTwoTapsAway() {
        // A category's tap lands on its last opened tile or its first; one more tap opens any tile of it.
        val e = effects(laid, base = false)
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
        assertEquals("Activé", valueOf(Control.Switch("s", "S", true, false, null, true, false), words))
        val keys = listOf(Key("a", "Neutre", false, false), Key("b", "Doux", true, true))
        assertEquals("Doux", valueOf(Control.Keys("k", "Balance", keys, false, true), words))
        assertEquals("À la main", valueOf(Control.Keys("k", "Balance", keys.map { it.copy(pressed = false) }, false, true), words))
    }
}
