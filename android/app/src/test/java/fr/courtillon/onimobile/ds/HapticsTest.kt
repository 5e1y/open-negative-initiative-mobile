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
    fun aWordInsideTheGapIsDroppedAChapterPassesThrough() {
        grammar.tick()
        time.advance(20)
        grammar.rest()
        time.advance(11)
        grammar.edge()
        time.advance(1)
        grammar.chapter()
        assertEquals(listOf(Word.TICK, Word.EDGE, Word.CHAPTER), heard.words)
    }

    @Test
    fun theCarouselsTicksSoftenWithSpeedAndSkipRowsPastItsLimit() {
        val rows = Detent(grammar)
        time.advance(250)
        rows.cross(1, 4f)
        time.advance(50)
        rows.cross(2, 20f)
        assertEquals(listOf(1f, 0.3f), heard.heard.map { it.second })
        // A block entered is a chapter in its row's tick's place, and only that.
        heard.heard.clear()
        time.advance(250)
        rows.block(true)
        rows.cross(6, 4f)
        assertEquals(listOf(Word.CHAPTER), heard.words)
    }

    @Test
    fun aCrossingOntoAnEndIsItsEdgeInTheTicksPlace() {
        val rows = Detent(grammar)
        time.advance(250)
        rows.end(true)
        assertTrue(rows.cross(0, 4f))
        time.advance(250)
        assertTrue(!rows.cross(1, 4f))
        assertEquals(listOf(Word.EDGE, Word.TICK), heard.words)
    }

    @Test
    fun theEveryOtherRowRuleKeepsTheEvenRows() {
        val rows = Detent(grammar)
        val played = (0..5).filter { row ->
            time.advance(33)
            val before = heard.heard.size
            rows.cross(row, 30f)
            heard.heard.size > before
        }
        assertEquals(listOf(0, 2, 4), played)
    }

    @Test
    fun anEdgeIsFeltOncePerArrivalAndAgainOnlyOnePercentBack() {
        val bound = Bound(grammar)
        repeat(50) {
            time.advance(40)
            bound.at(1f, 1f)
        }
        assertEquals(listOf(Word.EDGE), heard.words)
        time.advance(40)
        bound.at(0.995f, 1f)
        time.advance(40)
        bound.at(1f, 1f)
        assertEquals(1, heard.words.size)
        time.advance(40)
        bound.at(0.989f, 1f)
        time.advance(40)
        bound.at(1f, 1f)
        assertEquals(listOf(Word.EDGE, Word.EDGE), heard.words)
    }

    @Test
    fun aMagnetSpeaksAsItCatchesNeverWhileItHolds() {
        val magnet = Magnet(grammar)
        magnet.near(false)
        time.advance(40)
        magnet.near(true)
        // A tremor at the rest: the value stays caught, the rest is not said again.
        repeat(10) {
            time.advance(40)
            magnet.near(true)
        }
        assertEquals(listOf(Word.REST), heard.words)
    }

    @Test
    fun filesWrittenCloseTogetherAreOneTick() {
        repeat(5) {
            grammar.written()
            time.advance(30)
        }
        assertEquals(listOf(Word.TICK), heard.words)
    }

    @Test
    fun theSignatureIsACommitThenATickEightyMillisecondsOn() {
        time.advance(1000)
        grammar.signature()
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
