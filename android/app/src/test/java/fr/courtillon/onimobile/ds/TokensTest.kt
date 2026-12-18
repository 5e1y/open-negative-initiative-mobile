package fr.courtillon.onimobile.ds

import androidx.compose.foundation.shape.RoundedCornerShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** The Kotlin copy of the desktop's tokens, and the screens that must read them rather than numbers. */
class TokensTest {
    private val sources = File("src/main/java/fr/courtillon/onimobile")
    private val copy = File(sources, "ds/Tokens.kt")

    private fun sha256(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** The desktop's tokens.slint: `ONI_RS` names the Rust repository, else it sits beside this one. */
    private fun desktopTokens(): File? {
        val rs = System.getenv("ONI_RS")?.let(::File) ?: File("../../../open-negative-initiative-rs")
        return File(rs, "crates/oni-ui/ui/ds/tokens.slint").takeIf { it.isFile }
    }

    @Test
    fun theCopyWasGeneratedFromTheDesktopsTokensAsTheyStand() {
        val source = desktopTokens()
        assumeTrue("the Rust repository is not here: set ONI_RS to check the copy", source != null)
        val bytes = source!!.readBytes()
        val recorded = Regex("Source sha256: ([0-9a-f]{64})").find(copy.readText())?.groupValues?.get(1)
        assertEquals("Tokens.kt drifted from the desktop's tokens: run scripts/ds-tokens.py", sha256(bytes), recorded)
        // Twin: one byte more in the desktop's tokens no longer matches the copy.
        assertNotEquals(recorded, sha256(bytes + ' '.code.toByte()))
    }

    @Test
    fun theDesignSystemReadsTheGeneratedTokens() {
        // The hollow is the owner's studio recipe; the keypad's bands the Lab's own tokens.
        assertEquals(Studio.Keys.socket, DS.Colour.hollow)
        assertEquals(Tokens.Scanner.keyHeight, DS.ScannerStyle.keyHeight)
        assertEquals(Tokens.Scanner.bandCool, DS.ScannerStyle.bandCool)
        // Twin: two bands of the keypad are two tokens, so the check tells them apart.
        assertNotEquals(DS.ScannerStyle.bandCool, DS.ScannerStyle.bandWarm)
    }

    /** Every Kotlin file of the screens, however deep. */
    private fun screens() = File(sources, "ui").walkTopDown().filter { it.extension == "kt" }.toList()

    /**
     * Waves 2 and 3's files as 0.7.0 merged them, before their motion, gaps and type moved onto wave 1's verbs and
     * parts: named so the debt is seen and shrinks, every other file held to the rules.
     */
    private val unmovedMotion = setOf(
        "BarKey.kt", "BarKeyStyle.kt", "BaseLoupe.kt", "Caption.kt", "Chip.kt", "ChoiceRow.kt",
        "Compare.kt", "CoverFlight.kt", "DS.kt", "Develop.kt", "Dock.kt", "EditorScreen.kt", "Ending.kt",
        "ExportKey.kt", "Flight.kt", "Halo.kt", "Handoff.kt",
        "HomeScreen.kt", "Idle.kt", "Loupe.kt", "Odometer.kt", "OptionRail.kt", "Orient.kt", "PanelFolds.kt",
        "Preparing.kt", "ReadOnlyRoll.kt", "RollGhosts.kt", "RollModel.kt", "RollStyle.kt",
        "Rolling.kt", "Sheet.kt", "Slider.kt", "Strip.kt", "Surfacing.kt", "Switch.kt",
        "Turning.kt", "Weight.kt",
    )
    /** Screens still choosing a raw spring or tween: each one leaves this list when it moves to the verbs. */
    private val rawSpecs = setOf(
        "BaseLoupe.kt", "Compare.kt", "CoverFlight.kt", "EditorScreen.kt", "Handoff.kt", "HomeScreen.kt", "Idle.kt",
        "Loupe.kt", "Orient.kt", "PanelFolds.kt", "Preparing.kt", "ReadOnlyRoll.kt", "RollGhosts.kt", "Strip.kt", "Turning.kt",
    )
    private val unmovedGaps = setOf(
        "Dock.kt", "EditorScreen.kt", "Ending.kt", "Export.kt", "FlatTeach.kt", "HomeScreen.kt", "Idle.kt",
        "ReadOnlyRoll.kt", "RollGhosts.kt", "Strip.kt", "Unmeasured.kt",
    )
    private val unmovedType = setOf(
        "Ending.kt",
    )

    /** A size, a colour or a duration written as a number in a screen, outside the design system. */
    private val literal = Regex("""\b\d+(\.\d+)?\.(dp|sp)\b|Color\(0x|Color\(\d""")

    @Test
    fun noScreenWritesALiteralSizeOrColour() {
        val screens = screens()
        assertTrue(screens.any { it.name == "Voice.kt" })
        val found = screens.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (literal.containsMatchIn(line)) "${file.name}:${i + 1}: $line" else null }
        }
        assertEquals(emptyList<String>(), found)
        // Twin: the screens' old literals are what the pattern finds.
        assertTrue(literal.containsMatchIn("Modifier.height(120.dp).clip(RoundedCornerShape(12.dp))"))
        assertTrue(literal.containsMatchIn("Text(\"Forget\", color = Color(0xFFFF6B5E))"))
    }

    /** A gap a screen would write itself: a list's or row's spacing, or a padding read off the spacing scale. */
    private val spaced = Regex("""Arrangement\.spacedBy|(?i:padding)(Values)?\([^)]*DS\.Space\.|DS\.Rhythm\.""")

    @Test
    fun noScreenWritesItsOwnGaps() {
        val found = screens().filter { it.name !in unmovedGaps }.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (spaced.containsMatchIn(line)) "${file.name}:${i + 1}: $line" else null }
        }
        assertEquals("a screen spaces by Stack's parts, gutters() and the named arrangements, and names no rhythm", emptyList<String>(), found)
        // Twin: the screens' old gaps are what the pattern finds, a role's padding is not.
        assertTrue(spaced.containsMatchIn("Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {"))
        assertTrue(spaced.containsMatchIn("Column(Modifier.padding(horizontal = DS.Touch.edge, vertical = DS.Space.l)) {"))
        assertTrue(spaced.containsMatchIn("contentPadding = PaddingValues(start = ringRoom + DS.Space.xs)"))
        assertTrue(spaced.containsMatchIn("KeyPlate(Modifier.gutters().padding(top = DS.Rhythm.content))"))
        assertTrue(!spaced.containsMatchIn("Stack(Modifier.fillMaxWidth().padding(top = above)) {"))
    }

    /** A rule drawn across a surface: the deleted `Divider`, or the rule's stroke. */
    private val rule = Regex("""\bDivider\(|Stroke\.line\b""")

    @Test
    fun nothingIsRuled() {
        val all = sources.walkTopDown().filter { it.extension == "kt" }.toList() +
            File("src/debug/java").walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue(all.size > 10)
        val found = all.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (rule.containsMatchIn(line)) "${file.name}:${i + 1}: $line" else null }
        }
        assertEquals("things are parted by air and surface steps, never a rule", emptyList<String>(), found)
        // Twin: the panel's old rule and its stroke are what the pattern finds.
        assertTrue(rule.containsMatchIn("        Divider()"))
        assertTrue(rule.containsMatchIn("Box(modifier.fillMaxWidth().height(DS.Stroke.line))"))
        assertTrue(!rule.containsMatchIn("val hairline = Stroke.hairline"))
    }

    /** Every measure an object of the design system holds, by its name: a `Dp` is kept as a float. */
    private fun measures(holder: Any): Map<String, Float> = holder.javaClass.declaredFields
        .filter { java.lang.reflect.Modifier.isStatic(it.modifiers) && it.type == java.lang.Float.TYPE }
        .associate { f -> f.isAccessible = true; f.name to f.getFloat(null) }

    @Test
    fun theRhythmIsBuiltFromTheScaleAndTheCornersAreTheirOwn() {
        val scale = listOf(DS.Space.xs, DS.Space.s, DS.Space.sm, DS.Space.m, DS.Space.ml, DS.Space.l, DS.Space.xl, DS.Space.xxl)
        assertEquals(listOf(4f, 8f, 12f, 16f, 20f, 24f, 32f, 48f), scale.map { it.value })
        val steps = setOf(0f, 4f, 8f, 12f, 16f, 20f, 24f, 32f, 48f)
        val rhythm = measures(DS.Rhythm)
        assertEquals(
            mapOf("gutter" to 20f, "gutterWide" to 16f, "float" to 8f, "rowInset" to 8f, "rowText" to 12f, "under" to 4f, "content" to 24f, "label" to 8f, "section" to 32f, "sectionBelow" to 12f, "keyFoot" to 16f),
            rhythm.filterKeys { it in setOf("gutter", "gutterWide", "float", "rowInset", "rowText", "under", "content", "label", "section", "sectionBelow", "keyFoot") },
        )
        assertEquals("every rhythm on the scale", emptyMap<String, Float>(), rhythm.filterValues { it !in steps })
        // The spacing equation: a row's text stands at the gutter, its fill's inset plus its text's.
        assertEquals(DS.Rhythm.gutter, DS.Rhythm.rowInset + DS.Rhythm.rowText)
        assertEquals(
            mapOf("target" to 48f, "row" to 56f, "commit" to 52f, "bar" to 44f, "compact" to 40f, "glyph" to 24f, "chevron" to 20f),
            measures(DS.Touch).filterKeys { it in setOf("target", "row", "commit", "bar", "compact", "glyph", "chevron") },
        )
        val corners = measures(DS.Corner)
        assertEquals(mapOf("none" to 0f, "tile" to 6f, "pad" to 10f, "well" to 12f, "band" to 16f, "card" to 20f, "sheet" to 28f), corners)
        assertEquals(RoundedCornerShape(percent = 50), DS.Corner.full)
        // Concentric: a row in a card, a well in a sheet; the floor holds however deep a shape lies.
        assertEquals(DS.Corner.well, DS.Corner.inner(DS.Corner.card, DS.Rhythm.rowInset))
        assertEquals(DS.Corner.tile, DS.Corner.inner(DS.Corner.tile, DS.Corner.tile))
        // Twins: a corner written past the floor is not what the rule gives; a measure off the scale is found.
        assertNotEquals(DS.Corner.none, DS.Corner.inner(DS.Corner.tile, DS.Corner.tile))
        assertTrue(mapOf("odd" to 10f).filterValues { it !in steps }.isNotEmpty())
    }

    /** A face, a weight, a size, a tracking or a casing a screen sets itself, outside the type roles. */
    private val typeset = Regex("""FontFamily\.Monospace|\.uppercase\(|toUpperCase|fontWeight =|fontSize =|letterSpacing =""")

    /** A string literal, read from the line's start, and a hyphen-minus before a digit in one: a minus sign is U+2212. */
    private val literalString = Regex(""""(?:[^"\\]|\\.)*"""")
    private val hyphenated = Regex("""-\d""")

    private fun hyphen(line: String): Boolean = literalString.findAll(line).any { hyphenated.containsMatchIn(it.value) }

    private fun scan(found: (String) -> Boolean): List<String> = File(sources, "ui").listFiles { f -> f.extension == "kt" }.orEmpty().flatMap { file ->
        file.readLines().mapIndexedNotNull { i, line -> if (found(line)) "${file.name}:${i + 1}: $line" else null }
    }

    @Test
    fun noScreenSetsItsOwnTypeOrCasing() {
        assertEquals(emptyList<String>(), scan(typeset::containsMatchIn).filter { it.substringBefore(':') !in unmovedType })
        // Twin: the screens' old overrides are what the pattern finds.
        assertTrue(typeset.containsMatchIn("Label(word.uppercase(), role = TextRole.CAPTION)"))
        assertTrue(typeset.containsMatchIn("textStyle(TextRole.TITLE).copy(fontSize = DS.FilmStyle.count)"))
        assertTrue(typeset.containsMatchIn("style = style.copy(fontFamily = FontFamily.Monospace)"))
    }

    @Test
    fun noScreenWritesAHyphenForAMinus() {
        assertEquals(emptyList<String>(), scan(::hyphen))
        // Twin: a hyphen before a digit in a literal is found; a true minus, a subtraction between two literals are not.
        assertTrue(hyphen("Label(\"-0.48 EV\")"))
        assertTrue(!hyphen("Label(\"\u22120.48 EV\")"))
        assertTrue(!hyphen("val x = \"a\" + (total-1) + \"b\""))
    }

    /** A spec, an animation or the motion clock chosen outside `Motion.kt`, whose verbs own every one. */
    private val motion = Regex(
        """\b(spring|tween|keyframes|infiniteRepeatable|snap|exponentialDecay|Animatable|fadeIn|fadeOut)\(|\bSpring\.|\banimate\w*AsState\(|\banimateScrollTo|""" +
            """import androidx\.compose\.animation\.|\bMotionDurationScale\b""",
    )

    @Test
    fun noMotionIsChosenOutsideItsVerbs() {
        val app = File("src")
        val files = app.walkTopDown().filter { it.extension == "kt" && "/test/" !in it.path && it.name != "Motion.kt" }.toList()
        assertTrue(files.any { it.path.endsWith("ui/EditorScreen.kt") } && files.any { it.path.endsWith("ds/Button.kt") })
        val found = files.filter { it.name !in unmovedMotion }.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (motion.containsMatchIn(line)) "${file.name}:${i + 1}: $line" else null }
        }
        assertEquals(emptyList<String>(), found)
        // Twin: the call sites' old choices are what the pattern finds.
        assertTrue(motion.containsMatchIn("animateFloatAsState(1f, tween(DS.Motion.fadeInMs.toInt()), label = \"press\")"))
        assertTrue(motion.containsMatchIn("transitionSpec = { fadeIn() togetherWith fadeOut() }"))
        assertTrue(motion.containsMatchIn("animate(at, to, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))"))
        assertTrue(motion.containsMatchIn("import androidx.compose.animation.AnimatedVisibility"))
        assertTrue(motion.containsMatchIn("list.animateScrollToItem(max(0, open - 2))"))
    }

    /** A raw spring or tween in a screen: the screens' motion is the verbs', whatever else a screen is let off. */
    private val rawSpec = Regex("""\b(spring|tween)\(""")

    @Test
    fun noScreenChoosesARawSpec() {
        val ui = File("src/main/java/fr/courtillon/onimobile/ui")
        val files = ui.walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue(files.any { it.name == "Unmeasured.kt" })
        val found = files.filter { it.name !in rawSpecs }.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (rawSpec.containsMatchIn(line)) "${file.name}:${i + 1}: $line" else null }
        }
        assertEquals(emptyList<String>(), found)
        assertTrue(rawSpec.containsMatchIn("enter = slideInVertically(spring(0.8f, 400f))") && !rawSpec.containsMatchIn("springy("))
    }
}
