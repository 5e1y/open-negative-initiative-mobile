package fr.courtillon.onimobile.ds

/** An actuator that keeps every word it is told and its strength, in order. */
class RecordingActuator : Actuator {
    val heard = mutableListOf<Pair<Word, Float>>()
    val words: List<Word> get() = heard.map { it.first }

    override fun pulse(word: Word, scale: Float) {
        heard += word to scale
    }
}

/** A clock the test moves by hand, running what was posted on it as its time comes. */
class FakeTime {
    var now = 0L
        private set
    private val due = mutableListOf<Pair<Long, () -> Unit>>()

    fun post(ms: Long, block: () -> Unit) {
        due += now + ms to block
    }

    fun advance(ms: Long) {
        now += ms
        val ready = due.filter { it.first <= now }
        due.removeAll(ready)
        ready.forEach { it.second() }
    }
}

/** A grammar that records what it would say, on a clock the test moves. */
fun recording(actuator: Actuator = RecordingActuator(), time: FakeTime = FakeTime()) =
    Grammar(actuator, { time.now }, time::post)
