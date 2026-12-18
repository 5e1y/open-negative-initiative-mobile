package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Entry
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Lit
import uniffi.oni_mobile_ffi.Readout

/** A folded block's line: what the engine says is off its rest, in its order, as each control reads. */
class TeaserTest {
    private val fr = TeaserWords("Activé", "Désactivé") { "$it\u00A0+" }
    private val en = TeaserWords("On", "Off") { "$it\u00A0+" }

    private fun slider(value: String, atRest: Boolean, lean: String? = null): Control {
        val readout = Readout(lean, value, "", false, value, atRest)
        return Control.Slider("s$value", "Slider", 0.4f, 0.5f, emptyList(), readout, readout, false, null, emptyList(), Lit.Level, null, atRest, !atRest)
    }

    private fun choice(chosen: String?, atRest: Boolean, retouched: Boolean = false): Control = Control.Choice(
        "c", "Choice", listOf(Entry("neutral", "Neutre", ""), Entry("cool", "Froid", ""), Entry(null, "Aucun", "")), chosen, false, null, atRest, !atRest, retouched,
    )

    private fun switch(on: Boolean, atRest: Boolean): Control = Control.Switch("w", "Switch", on, false, null, atRest, !atRest)

    private fun keys(pressed: String?, atRest: Boolean): Control = Control.Keys(
        "k", "Keys", listOf(Key("auto", "Auto", pressed == "auto", false), Key("as_shot", "Prise de vue", pressed == "as_shot", false)), atRest, !atRest,
    )

    private fun block(vararg controls: Control) = Block("Couleur", "Couleur", "COULEUR", controls.toList())

    @Test
    fun whatIsOffItsRestIsJoinedInTheEnginesOrder() {
        val b = block(slider("−0,48", false), slider("0,00", true), slider("+0,06", false), choice("cool", false))
        assertEquals("−0,48 · +0,06 · Froid", teaser(b, fr, "au repos"))
    }

    @Test
    fun aSlidersLeanIsReadWithItsValue() {
        assertEquals("Froid −0,48", teaser(block(slider("−0,48", false, lean = "Froid")), fr, "au repos"))
    }

    @Test
    fun aChoiceDepartedFromReadsWithItsPlusAndOneAtRestIsLeftOut() {
        assertEquals("Neutre\u00A0+", teaser(block(choice("neutral", false, retouched = true)), fr, "au repos"))
        assertEquals("au repos", teaser(block(choice("neutral", true)), fr, "au repos"))
        // An option with no key is an option all the same.
        assertEquals("Aucun", teaser(block(choice(null, false)), fr, "au repos"))
    }

    @Test
    fun aSwitchAndAKeyOffTheirRestSayTheirState() {
        assertEquals("Désactivé · Prise de vue", teaser(block(switch(false, false), keys("as_shot", false)), fr, "au repos"))
        assertEquals("On", teaser(block(switch(true, false), keys("auto", true)), en, "at rest"))
        // Keys off their rest with none pressed have nothing to read.
        assertEquals("at rest", teaser(block(keys(null, false)), en, "at rest"))
    }

    @Test
    fun nothingOffItsRestIsTheRestWordInEachLanguageAndAnEmptyBlockIsNone() {
        val still = block(slider("0,00", true), switch(true, true), keys("auto", true))
        assertEquals("au repos", teaser(still, fr, "au repos"))
        assertEquals("at rest", teaser(still, en, "at rest"))
        assertEquals(0, teaserParts(still, fr).size)
        assertNull(teaser(block(), fr, "au repos"))
    }
}
