package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Direction §8: the tokens, words and motions v3 removed are gone from every source, not kept beside the new ones. */
class RemovedTokensTest {
    private val roots = listOf(File("src/main/java"), File("src/debug/java"))

    /** The v2 inks and signals, the old radius and greys, the eight-word grammar's extra words, the banned motions. */
    private val removed = Regex(
        listOf(
            """DS\.Ink\b""", """DS\.Signal\b""", """DS\.Radius\b""", """WorkEdge""", """\.workEdge\(""", """\.recede\(""",
            """Colour\.(raised|lifted|pressed|hand|skeleton|lens|latch|railLit|screen|separator|track|rail|handle)\b""",
            """Word\.(CHAPTER|LAND|HOLD)\b""", """\bTone\.(PRIMARY|SECONDARY|TERTIARY|SELECTED|ACCENT|ON_FILL)\b""",
            """\bTextRole\.(MICRO|PRINT|KEY|HEADING|Z_TITLE|Z_SCREEN|Z_FIGURE)\b""", """ButtonKind\.(KEYCAP|PLAIN|AWAITED)\b""",
            """\banimate(Pop|Sheet|Settle|Handover|Grab|Landing|Catch|Recede)\(""", """\b(breath|beam|cascade)\(""", """OdometerPace""",
            """Type\.(zFigure|zScreen|zTitle|heading|figure|micro|print|chip|markCompact|brandFamily)\b""",
            """TabsStyle\.(pill|pillRadius)\b""", """\.pill\(\)""",
            """StripStyle\.(gap|rim|padRadius|padFace|pickRing\w*|ringRoom)\b""", """Corner\.pad\b""", """selectedRound""",
            """EditorStyle\.(panelLeast|openGap|panelFoot)\b""", """PanelStyle\.(cue\w+|open)\b""", """\bFoldStyle\b""", """\bcardFill\b""",
            """HomeStyle\.(rail|sideWidest)\b""", """ExportStyle\.heroSmall\b""",
            // r23: the typed entry and the section head over the zone are gone.
            """FieldStyle\.entryMin\b""", """\b(EntrySheet|EntryRow|entryStacks|Keypad|SideHead)\b""",
            """ToolsStyle\.(overline|zoneLine|headTall|headTop|headSide|nameLeast|sectionChevron\w*)\b""",
        ).joinToString("|"),
    )

    @Test
    fun noSourceUsesARemovedToken() {
        val found = roots.flatMap { root ->
            root.walk().filter { it.isFile && it.extension == "kt" }.flatMap { file ->
                file.readLines().mapIndexedNotNull { i, line -> if (removed.containsMatchIn(line)) "${file.name}:${i + 1}: ${line.trim()}" else null }
            }.toList()
        }
        assertEquals(emptyList<String>(), found)
        // Twins: an old ink and an old word are found; the new ones are not.
        assertTrue(removed.containsMatchIn("""color = DS.Ink.tertiary"""))
        assertTrue(removed.containsMatchIn("""haptics.play(Word.HOLD)"""))
        assertFalse(removed.containsMatchIn("""color = DS.Colour.ink2"""))
        assertFalse(removed.containsMatchIn("""haptics.play(Word.COMMIT)"""))
        assertFalse(removed.containsMatchIn("""haptics.play(Word.REFUSE)"""))
        // The tabs' keycap pill became a flat face: the pill is found, the face is not.
        assertTrue(removed.containsMatchIn("""cap(DS.TabsStyle.pill, at, box, r)"""))
        assertFalse(removed.containsMatchIn("""drawRoundRect(DS.TabsStyle.face, at, box, corner)"""))
        assertTrue(removed.containsMatchIn("""Arrangement.spacedBy(DS.StripStyle.gap)"""))
        assertTrue(removed.containsMatchIn("""RoundedCornerShape(DS.Corner.pad)"""))
        assertFalse(removed.containsMatchIn("""val gap = GateStyle.gap"""))
        assertFalse(removed.containsMatchIn("""DS.StripStyle.ringGap"""))
        assertTrue(removed.containsMatchIn("""val over = ToolsStyle.overline"""))
        assertFalse(removed.containsMatchIn("""val band = ToolsStyle.zoneBand"""))
    }
}
