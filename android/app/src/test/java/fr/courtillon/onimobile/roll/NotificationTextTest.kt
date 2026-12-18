package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.R
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** The app's strings of one locale read from its resource file, formatted as Android formats them. */
private class FileWords(folder: String, private val locale: Locale) : Words {
    private val strings = HashMap<String, String>()
    private val plurals = HashMap<String, Map<String, String>>()

    init {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml"))
        val unescape = { s: String -> s.replace(Regex("""\\u([0-9A-Fa-f]{4})""")) { it.groupValues[1].toInt(16).toChar().toString() }.replace("\\'", "'") }
        val s = doc.getElementsByTagName("string")
        for (i in 0 until s.length) s.item(i).let { strings[it.attributes.getNamedItem("name").nodeValue] = unescape(it.textContent) }
        val p = doc.getElementsByTagName("plurals")
        for (i in 0 until p.length) {
            val node = p.item(i)
            val items = node.childNodes
            plurals[node.attributes.getNamedItem("name").nodeValue] = (0 until items.length).map(items::item).filter { it.nodeName == "item" }
                .associate { it.attributes.getNamedItem("quantity").nodeValue to unescape(it.textContent) }
        }
    }

    private fun name(id: Int, of: Class<*>) = of.fields.first { it.getInt(null) == id }.name

    override fun string(id: Int, vararg args: Any) = strings.getValue(name(id, R.string::class.java)).format(locale, *args)

    override fun plural(id: Int, n: Int, vararg args: Any): String {
        val forms = plurals.getValue(name(id, R.plurals::class.java))
        val one = if (locale.language == "fr") n <= 1 else n == 1
        return forms.getValue(if (one) "one" else "other").format(locale, *args)
    }
}

/** The notification's line and the screen's time, in French and English, each with the clock as its locale writes it. */
class NotificationTextTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val fr = FileWords("values-fr", Locale.FRENCH)
    private val en = FileWords("values", Locale.ENGLISH)
    private val minute = RunClock.MINUTE

    /** 20:47:10 on a December evening in Paris. */
    private val wall = LocalDateTime.of(2026, 12, 17, 20, 47, 10).atZone(zone).toInstant().toEpochMilli()
    private val run = FrameRun(24, 9, List(9) { it * 1000L }, begunAt = 0)

    @Test
    fun theNotificationSaysTheCountAndTheFinishAsTheScreen() = alone {
        val e = Estimate.Ready(0, 50 * minute)
        // 21:37:10, rounded up to five minutes.
        assertEquals("9 sur 24 · prêt vers 21\u00A0h\u00A040", noticeText(run, e, fr, Clock(Locale.FRENCH, zone, false), wall))
        assertEquals("Prêt vers 21\u00A0h\u00A040", said(e, fr, Clock(Locale.FRENCH, zone, false), wall)!!.text)
        assertEquals("9 of 24 · ready around 9:40\u00A0pm", noticeText(run, e, en, Clock(Locale.ENGLISH, zone, false), wall))
        assertEquals("9 of 24 · ready around 21:40", noticeText(run, e, en, Clock(Locale.ENGLISH, zone, true), wall))
    }

    @Test
    fun theTimeItselfIsSetApartFromItsWords() = alone {
        val s = said(Estimate.Ready(0, 50 * minute), fr, Clock(Locale.FRENCH, zone, false), wall)!!
        assertEquals("21\u00A0h\u00A040", s.text.substring(s.value.first, s.value.last + 1))
    }

    @Test
    fun pastMidnightItSaysTomorrow() = alone {
        val e = Estimate.Ready(0, 4 * 60 * minute)
        assertEquals("9 sur 24 · prêt demain vers 0\u00A0h\u00A050", noticeText(run, e, fr, Clock(Locale.FRENCH, zone, false), wall))
        assertEquals("Ready tomorrow around 0:50", said(e, en, Clock(Locale.ENGLISH, zone, true), wall)!!.text)
    }

    @Test
    fun underAQuarterHourTheScreenCountsDownAndTheShadeKeepsTheTime() = alone {
        val e = Estimate.Ready(0, 12 * minute + 1)
        assertEquals("Encore environ 13\u202Fmin", said(e, fr, Clock(Locale.FRENCH, zone, false), wall)!!.text)
        assertEquals("About 13\u202Fmin left", said(e, en, Clock(Locale.ENGLISH, zone, false), wall)!!.text)
        assertEquals("9 sur 24 · prêt vers 21\u00A0h\u00A000", noticeText(run, e, fr, Clock(Locale.FRENCH, zone, false), wall))
        assertEquals("Prêt dans 25\u202Fs", said(Estimate.Ready(0, 21_000), fr, Clock(Locale.FRENCH, zone, false), wall)!!.text)
    }

    @Test
    fun earlyItEstimatesAndNamesNoTime() = alone {
        assertEquals("9 sur 24", noticeText(run, Estimate.Estimating(), fr, Clock(Locale.FRENCH, zone, false), wall))
        assertEquals("Estimation…", said(Estimate.Estimating(), fr, Clock(Locale.FRENCH, zone, false), wall)!!.text)
        assertEquals("Écriture des réglages…", said(Estimate.Writing, fr, Clock(Locale.FRENCH, zone, false), wall)!!.text)
        assertEquals(null, said(Estimate.Idle, fr, Clock(Locale.FRENCH, zone, false), wall))
    }

    @Test
    fun theEndsAreSaidInBothLanguages() = alone {
        assertEquals("Rouleau prêt · 24 photos", fr.plural(R.plurals.notif_ready, 24, 24))
        assertEquals("Roll ready · 1 photo", en.plural(R.plurals.notif_ready, 1, 1))
        assertEquals("Arrêter…", fr.string(R.string.notif_stop_action))
    }
}
