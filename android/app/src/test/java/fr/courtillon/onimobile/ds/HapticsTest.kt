package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The haptic grammar's rules on a clock moved by hand, and the one file allowed to speak to the motor. */
class HapticsTest {
    private val heard = RecordingActuator()
    private val time = FakeTime()
    private val grammar = recording(heard, time)

    @Test
    fun aWordInsideTheGapWaitsForItsEndAndTheNewestWins() {
        grammar.tick()
        time.advance(20)
        grammar.rest()
        time.advance(5)
        grammar.edge()
        assertEquals(listOf(Word.TICK), heard.words)
        time.advance(5)
        assertEquals(listOf(Word.TICK, Word.EDGE), heard.words)
        time.advance(100)
        assertEquals(listOf(Word.TICK, Word.EDGE), heard.words)
    }

    @Test
    fun theGrammarHasFiveWords() {
        assertEquals(listOf(Word.TICK, Word.REST, Word.EDGE, Word.COMMIT, Word.REFUSE), Word.entries.toList())
    }

    @Test
    fun doneIsACommitThenATickEightyMillisecondsOn() {
        time.advance(1000)
        grammar.done()
        time.advance(79)
        assertEquals(listOf(Word.COMMIT), heard.words)
        time.advance(1)
        assertEquals(listOf(Word.COMMIT, Word.TICK), heard.words)
    }

    private val sources = listOf(File("src/main/java"), File("src/debug/java"))
    private val haptics = File("src/main/java/fr/courtillon/onimobile/ds/Haptics.kt")

    /** Any way to the motor, or Compose's own haptics, which lack half the words. */
    private val motor = Regex("""performHapticFeedback|Vibrator|VibrationEffect|VibrationAttributes|HapticFeedbackConstants|LocalHapticFeedback|HapticFeedbackType""")

    @Test
    fun onlyHapticsSpeaksToTheMotor() {
        assertTrue(haptics.isFile)
        val found = sources.flatMap { root ->
            root.walk().filter { it.isFile && it.extension == "kt" && it.canonicalFile != haptics.canonicalFile }.flatMap { file ->
                file.readLines().mapIndexedNotNull { i, line -> if (motor.containsMatchIn(line)) "${file.path}:${i + 1}: ${line.trim()}" else null }
            }.toList()
        }
        assertEquals(emptyList<String>(), found)
    }

    @Test
    fun theMotorsPatternFindsAStrayCall() {
        assertTrue(motor.containsMatchIn("""    haptic.performHapticFeedback(HapticFeedbackType.LongPress)"""))
        assertTrue(motor.containsMatchIn("""    val v = context.getSystemService(Vibrator::class.java)"""))
        assertTrue(motor.containsMatchIn("""    val haptic = LocalHapticFeedback.current"""))
        assertTrue(motor.containsMatchIn("""    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)"""))
        assertTrue(motor.containsMatchIn("""    val confirm = HapticFeedbackConstants.CONFIRM"""))
        assertTrue(motor.containsMatchIn("""    val touch = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)"""))
        assertTrue(!motor.containsMatchIn("""    haptics.tick()"""))
    }
}
