package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** One language's words as the phone shows them: each string, and each plural item as `key#quantity`. */
internal object Words {
    fun read(dir: String, res: File = File("src/main/res")): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, "$dir/strings.xml"))
        val out = linkedMapOf<String, String>()
        val strings = doc.getElementsByTagName("string")
        for (i in 0 until strings.length) (strings.item(i) as Element).let { out[it.getAttribute("name")] = shown(it.textContent) }
        val plurals = doc.getElementsByTagName("plurals")
        for (i in 0 until plurals.length) {
            val p = plurals.item(i) as Element
            val items = p.getElementsByTagName("item")
            for (j in 0 until items.length) (items.item(j) as Element).let { out["${p.getAttribute("name")}#${it.getAttribute("quantity")}"] = shown(it.textContent) }
        }
        return out
    }

    /** A resource's escapes resolved: \uXXXX, \n, \' and \". */
    private fun shown(raw: String): String = Regex("""\\u([0-9a-fA-F]{4})|\\n|\\'|\\"""").replace(raw) { m ->
        when (m.value) {
            "\\n" -> "\n"
            "\\'" -> "'"
            "\\\"" -> "\""
            else -> m.groupValues[1].toInt(16).toChar().toString()
        }
    }
}

/** ONI's voice as the top of both strings.xml writes it: the same words in two languages, said one way. */
class VoiceTest {
    private val sources = File("src/main/java/fr/courtillon/onimobile")

    private val en by lazy { Words.read("values") }
    private val fr by lazy { Words.read("values-fr") }
    private val placeholder = Regex("""%(\d+\$)?(0\d)?[ds]""")
    private fun words(text: String) = placeholder.replace(text, "")

    @Test
    fun bothLanguagesSayTheSameThings() {
        assertEquals(en.keys - "app_name", fr.keys)
        val drift = en.keys.filter { it in fr }.filter { k -> placeholders(en.getValue(k)) != placeholders(fr.getValue(k)) }
        assertEquals(emptyList<String>(), drift)
        // Twin: a dropped figure is a drift.
        assertTrue(placeholders("%1\$d of %2\$d") != placeholders("%1\$d sur"))
    }

    @Test
    fun theSpecimenSaysTheSameThingsInBoth() {
        val debug = File("src/debug/res")
        val (specimenEn, specimenFr) = Words.read("values", debug) to Words.read("values-fr", debug)
        assertTrue(specimenEn.isNotEmpty())
        assertEquals(specimenEn.keys, specimenFr.keys)
        assertEquals(emptyList<String>(), specimenFr.mapNotNull { (k, v) -> frenchFaults(v).takeIf { it.isNotEmpty() }?.let { "$k: $it" } })
    }

    private fun placeholders(text: String) = placeholder.findAll(text).map { it.value }.sorted().toList()

    /** French typography: curly apostrophes, U+202F before a high sign, a decimal comma. */
    private fun frenchFaults(text: String): List<String> {
        val faults = mutableListOf<String>()
        if ('\'' in text || '"' in text) faults += "straight quote"
        val bare = words(text).replace("%%", "%")
        Regex("""(.)?([:;?!%])""").findAll(bare).filter { it.groupValues[1] != "\u202F" }.forEach { faults += "no U+202F before ${it.groupValues[2]}" }
        if (Regex("""\.[0-9]""").containsMatchIn(bare)) faults += "decimal point"
        return faults
    }

    @Test
    fun frenchIsSetInFrenchTypography() {
        val raw = File("src/main/res/values-fr/strings.xml").readText()
        assertTrue("an escaped apostrophe in French", "\\'" !in raw)
        val found = fr.mapNotNull { (k, v) -> frenchFaults(v).takeIf { it.isNotEmpty() }?.let { "$k: $it" } }
        assertEquals(emptyList<String>(), found)
        // Twin: each fault the rule names is found.
        assertEquals(4, frenchFaults("L'export : 1.5 %%").size)
        assertEquals(emptyList<String>(), frenchFaults("L’export\u202F: 1,5\u202F%%"))
    }

    @Test
    fun englishCarriesNoStraightApostrophe() {
        assertEquals(emptyList<String>(), en.filterValues { '\'' in it || '"' in it }.keys.toList())
    }

    @Test
    fun noKeySaysOk() {
        assertEquals(emptyList<String>(), (en + fr.mapKeys { "fr:${it.key}" }).filterValues { it.trim().equals("OK", true) }.keys.toList())
    }

    /** What the person sees is a photo, in both languages; the phone's own Pictures folder keeps its name. */
    private val otherWord = Regex("""\b(images?|vues?|frames?)\b""", RegexOption.IGNORE_CASE)

    @Test
    fun aFrameIsAlwaysAPhoto() {
        val found = (en + fr.mapKeys { "fr:${it.key}" }).filterValues { otherWord.containsMatchIn(it.replace("Images/", "")) }.keys.toList()
        assertEquals(emptyList<String>(), found)
        // Twin: the words the voice left are found, the photo is not.
        assertTrue(otherWord.containsMatchIn("chaque image") && otherWord.containsMatchIn("every frame"))
        assertTrue(!otherWord.containsMatchIn("chaque photo"))
    }

    /**
     * The names English writes in capitals, the phone's Files and Pictures among them; every other word after a
     * sentence's first is lower case.
     */
    private val names = listOf("Open Negative Initiative", "ONI", "JPEG", "TIFF", "RAW", "sRGB", "B&W", "C-41", "USB", "Files", "Pictures")

    /** The film's edge print, in capitals as film prints it. */
    private val printed = setOf("strip_colour", "strip_bw")

    private fun titleCased(text: String): List<String> {
        var bare = words(text)
        names.forEach { bare = bare.replace(it, "x") }
        val tokens = Regex("""\S+""").findAll(bare).toList()
        return tokens.filterIndexed { i, t ->
            val opens = i == 0 || tokens[i - 1].value.last() in ".!?" || '\n' in bare.substring(tokens[i - 1].range.last + 1, t.range.first)
            !opens && t.value.first().isUpperCase()
        }.map { it.value }
    }

    @Test
    fun englishIsInSentenceCase() {
        // A photo's tags are written in capitals, the one place the direction keeps them.
        val found = (en - printed).filterKeys { !it.startsWith("tag_") }.mapNotNull { (k, v) -> titleCased(v).takeIf { it.isNotEmpty() }?.let { "$k: $it" } }
        assertEquals(emptyList<String>(), found)
        // Twin: title case is found, a second sentence and the names are not.
        assertEquals(listOf("Roll"), titleCased("Open a Roll"))
        assertEquals(emptyList<String>(), titleCased("ONI reads JPEG. Your edits are kept."))
    }

    private fun sentences(text: String) = text.split(Regex("""(?<=[.!?])\s+""")).count { words(it).any(Char::isLetter) }

    @Test
    fun noValueRunsPastTwoSentences() {
        val found = (en + fr.mapKeys { "fr:${it.key}" }).filterValues { sentences(it) > 2 }.keys.toList()
        assertEquals(emptyList<String>(), found)
        // Twin: a third sentence is counted, a path on its own line is not.
        assertEquals(3, sentences("One. Two. Three."))
        assertEquals(2, sentences("One. Two.\n%1\$s"))
    }

    /** Capitals come from the strings or the engine, never from a transform. */
    @Test
    fun noScreenShoutsInCapitals() {
        val caps = Regex("""\.uppercase\(\)|textAllCaps""")
        val files = listOf("ui", "ds").flatMap { File(sources, it).walkTopDown().filter { f -> f.extension == "kt" }.toList() }
        assertTrue(files.isNotEmpty())
        val found = files.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (caps.containsMatchIn(line)) "${file.name}:${i + 1}" to line else null }
        }
        assertEquals(emptyList<String>(), found.map { it.first })
    }

    /** A figure as the reader sees it: each placeholder a digit. */
    private fun figures(text: String) = placeholder.replace(text, "0")

    /** A unit after a figure with any space but U+202F, or none: the direction's Figures, in both languages. */
    private val looseUnit = Regex("""\d(?:[ \u00A0])?(s|min|bits|Mo|Go|MB|GB|EV)\b""")

    @Test
    fun aUnitSitsAfterANarrowSpace() {
        val found = (en + fr.mapKeys { "fr:${it.key}" }).filterValues { looseUnit.containsMatchIn(figures(it)) }.keys.toList()
        assertEquals(emptyList<String>(), found)
        // Twin: a plain space, a U+00A0 and none are found, U+202F is not.
        assertTrue(listOf("48 s", "48\u00A0s", "16bits").all { looseUnit.containsMatchIn(it) })
        assertTrue(!looseUnit.containsMatchIn(figures("%1\$d\u202Fmin %2\$d\u202Fs")))
    }

    /** Every string and plural is said by the app: a word left behind is a word no one checks. */
    @Test
    fun everyKeyIsSaid() {
        val src = File("src")
        val code = src.walkTopDown().filter { it.isFile && "/test/" !in it.path && (it.extension == "kt" || it.extension == "xml") }
            .filter { it.name != "strings.xml" }.joinToString("\n") { it.readText() }
        val keys = en.keys.map { it.substringBefore('#') }.toSet()
        val unsaid = keys.filter { k -> !Regex("""R\.(string|plurals)\.$k\b|@string/$k\b""").containsMatchIn(code) }
        assertEquals(emptyList<String>(), unsaid)
    }

    /** Figures go through ui/Voice.kt, in the screen's locale: no screen formats a number with a format of its own. */
    @Test
    fun noScreenFormatsADecimal() {
        val format = Regex(""""%\.""")
        val files = listOf("ui", "ds").flatMap { File(sources, it).walkTopDown().filter { f -> f.extension == "kt" }.toList() }
        val found = files.flatMap { file -> file.readLines().mapIndexedNotNull { i, line -> if (format.containsMatchIn(line)) "${file.name}:${i + 1}" else null } }
        assertEquals(emptyList<String>(), found)
        // Twin: the format the scan refuses.
        assertTrue(format.containsMatchIn("val s = \"%.1f\".format(x)"))
    }
}
