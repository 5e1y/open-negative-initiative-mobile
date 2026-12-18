package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every public component of the design system shows in the specimen, so a new one cannot be left out of it. */
class CanonTest {
    private val ds = File("src/main/java/fr/courtillon/onimobile/ds")
    /** The specimen and its plates. */
    private val specimen = File("src/debug/java/fr/courtillon/onimobile/ds")

    /** What the specimen shows only inside others, or no phone screen lays. */
    private val exempt = setOf(
        // A glyph inside every key, a block's engraved title inside its head.
        "Icon", "Engraved",
        // The desktop Lab's scanner keypad, kept for its screen: no screen of the phone lays it.
        "Keypad", "KeyRow", "Key", "LabScreen",
        // The haptic grammar's provider and the flight's layer, laid once at the root: nothing to see at rest.
        "ProvideHaptics", "FlightLayer",
        // Motion's verbs: they lay nothing of their own, only how their content comes and goes; its shelf draws them.
        "Appear", "Dissolve", "Fold", "GiveWay", "Rise",
        // The notices' host, laid once at the root over the screens: what it lays is the capsule.
        "NoticeHost",
        // The export, entry and more cards' host over a screen: the shots show it, the specimen has no screen under it.
        "Overlay",
    )

    /** A public composable named as a component: a capital after `@Composable fun`, a receiver allowed, no visibility. */
    private val component = Regex("""@Composable\s+fun\s+(?:\w+\.)?([A-Z]\w*)\s*[(<]""")

    private fun components(source: String): Set<String> = component.findAll(source).map { it.groupValues[1] }.toSet()

    private fun missing(sources: Map<String, String>, shown: String): List<String> = sources
        .flatMap { (file, text) -> components(text).filter { it !in exempt && !Regex("""\b$it\(""").containsMatchIn(shown) }.map { "$file: $it" } }
        .sorted()

    @Test
    fun everyComponentShowsInTheSpecimen() {
        val sources = ds.listFiles { f -> f.extension == "kt" }.orEmpty().associate { it.name to it.readText() }
        val shown = specimen.listFiles { f -> f.extension == "kt" }.orEmpty().joinToString("\n") { it.readText() }
        assertEquals(emptyList<String>(), missing(sources, shown))
        // The scan finds the components, so a pass is not an empty scan's.
        val found = sources.values.flatMap { components(it) }.toSet()
        assertTrue(found.containsAll(listOf("Button", "Tabs", "ValueRow", "Group", "Dialog", "TextField", "WarningBand", "Key")))
        // An exemption names a component that still is one.
        assertTrue(found.containsAll(exempt))
        // Twin: a new pill nobody shows is reported; a private or internal one is no component.
        val fake = "@Composable\nfun Pill(text: String) {}\n@Composable\nprivate fun Hidden() {}\n@Composable\ninternal fun Kept() {}"
        assertEquals(listOf("Pill.kt: Pill"), missing(mapOf("Pill.kt" to fake), shown))
    }
}
