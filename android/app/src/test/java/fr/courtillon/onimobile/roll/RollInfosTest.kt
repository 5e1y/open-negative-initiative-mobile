package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import java.io.File
import kotlin.io.path.createTempDirectory
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A roll's infos handed on: every photo's values whole, what they share said once, nothing of the person's. */
class RollInfosTest {
    private val root = createTempDirectory("infos").toFile()

    @After
    fun after() { root.deleteRecursively() }

    private fun sidecar(white: Double, stretch: String = "") = """{"format":"oni-frame","version":99,
        "original":{"print":"698-2026:11:27-b275"},
        "exifLine":{"camera":"Nikon FM2","artist":"Jane Doe","copyright":"Jane Doe 2026"},
        "settings":{"mode":"negative","gains":{"stops":[-0.8149321,0.0,$white]},
        "rollReference":{"black":[0.4213083,0.4212422,0.42782328],"whites":"extremes"},
        "print":{"exposure":0.0,"whitePoint":$white}$stretch}}"""

    private fun roll(name: String, vararg photos: Pair<String, String>) = File(root, name).apply {
        mkdirs()
        File(this, ".oni-roll.json").writeText("""{"id":"6A2D","name":"$name","stock":"kodak-gold-200"}""")
        for ((photo, text) in photos) File(this, "$photo.json").writeText(text)
    }

    /** `own` laid over `alike`, as a reader puts a photo back together. */
    private fun over(alike: JSONObject, own: JSONObject): JSONObject = JSONObject(alike.toString()).apply {
        for (k in own.keys()) {
            val (a, o) = opt(k) to own.get(k)
            put(k, if (a is JSONObject && o is JSONObject) over(a, o) else o)
        }
    }

    private fun sorted(o: JSONObject): String =
        o.keys().asSequence().sorted().joinToString(",", "{", "}") { k -> k + ":" + o.get(k).let { if (it is JSONObject) sorted(it) else if (it is Number) "${it.toDouble()}" else "$it" } }

    @Test
    fun eachPhotoComesBackWholeFromWhatIsAlikeAndItsOwn() = alone {
        val texts = listOf("P1.RW2" to sidecar(0.31326926), "P2.RW2" to sidecar(0.25), "P3.RW2" to sidecar(0.31326926, ""","balanceFilters":[0.1,0.0,-0.2]"""))
        val folder = roll("Gold 200", *texts.toTypedArray())
        // A Mac's twin, another program's JSON and a photo with no sidecar are no photos of it.
        File(folder, "._P1.RW2.json").writeText(sidecar(9.0))
        File(folder, "notes.json").writeText("""{"a":1}""")
        val infos = rollInfos(listOf(folder), "1.0")!!
        assertEquals(3, infos.photos)
        val told = JSONObject(infos.text).getJSONArray("rolls").getJSONObject(0)
        assertEquals("kodak-gold-200", told.getJSONObject("roll").getString("stock"))
        val (alike, photos) = told.getJSONObject("alike") to told.getJSONObject("photos")
        assertEquals("extremes", alike.getJSONObject("settings").getJSONObject("rollReference").getString("whites"))
        assertEquals(texts.map { it.first }.toSet(), photos.keys().asSequence().toSet())
        for ((name, text) in texts) {
            val whole = JSONObject(text).apply { remove("original"); getJSONObject("exifLine").apply { remove("artist"); remove("copyright") } }
            assertEquals(sorted(whole), sorted(over(alike, photos.getJSONObject(name))))
        }
        // Twin: another photo's own values give another photo.
        assertNotEquals(sorted(over(alike, photos.getJSONObject("P1.RW2"))), sorted(over(alike, photos.getJSONObject("P2.RW2"))))
    }

    @Test
    fun noPathNoPrintAndNoNameGoes() = alone {
        val text = rollInfos(listOf(roll("Gold 200", "P1.RW2" to sidecar(0.3), "P2.RW2" to sidecar(0.4))), "1.0")!!.text
        for (kept in listOf(root.path, "Jane", "b275", "original")) assertFalse(kept, kept in text)
        // Twin: the camera, no person's name, is told.
        assertTrue("Nikon FM2" in text)
    }

    @Test
    fun severalRollsGoAsOneTextAndOneOutOfReachIsLeftOut() = alone {
        val both = listOf(roll("Gold 200", "P1.RW2" to sidecar(0.3)), roll("Ultramax", "P1.RW2" to sidecar(0.4), "P2.RW2" to sidecar(0.5)))
        val infos = rollInfos(both + File(root, "gone"), "1.0")!!
        val rolls = JSONObject(infos.text).getJSONArray("rolls")
        assertEquals(listOf("Gold 200", "Ultramax"), List(rolls.length()) { rolls.getJSONObject(it).getString("name") })
        assertEquals(3, infos.photos)
        assertNull(rollInfos(listOf(File(root, "gone"), roll("Never prepared")), "1.0"))
    }
}
