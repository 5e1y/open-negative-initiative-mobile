package fr.courtillon.onimobile.roll

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.ImageBitmap
import fr.courtillon.onimobile.shots.paparazzi
import fr.courtillon.onimobile.shots.placeholder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** The chooser's folders: what it lists and leaves out, its way in and up, a disk unplugged, what is picked and read. */
@OptIn(ExperimentalCoroutinesApi::class)
class FoldersTest {
    // Only for layoutlib's bitmaps: nothing is rendered.
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val top = Files.createTempDirectory("folders").toFile()
    private val ssd = Drive("SSD", File(top, "ssd").path)
    private val phone = Drive("Téléphone", File(top, "phone").path, own = true)
    private var disks = listOf(ssd, phone)
    private val asked = mutableListOf<String>()
    private var drawn: (String) -> ImageBitmap? = { placeholder(36, 24) }

    @After
    fun after() {
        top.deleteRecursively()
    }

    private fun lay(vararg files: String) = files.forEach { File(top, it).run { parentFile!!.mkdirs(); createNewFile() } }

    private fun TestScope.folders() = Folders(backgroundScope, StandardTestDispatcher(testScheduler), { disks }) { asked += it; drawn(it) }

    /** The state written now seen by the readers, which then run until they wait. */
    private fun TestScope.settle() = repeat(8) {
        Snapshot.sendApplyNotifications()
        testScheduler.advanceUntilIdle()
        testScheduler.advanceTimeBy(300)
        testScheduler.runCurrent()
    }

    private fun names(paths: List<String>?) = paths.orEmpty().map { it.substringAfterLast('/') }

    @Test
    fun aFolderListsItsFoldersThenItsPhotosAsCountedAndNothingThatIsNone() = runTest {
        lay("ssd/Scans/Roll 10/a.nef", "ssd/Scans/Roll 2/a10.nef", "ssd/Scans/Roll 2/a2.nef", "ssd/Scans/Roll 2/a2.nef.json", "ssd/Scans/Roll 2/._a2.nef")
        lay("ssd/Scans/Notes/plan.pdf", "ssd/Scans/.trash/b.nef", "ssd/Scans/Years/2026/c.nef", "ssd/Scans/loose.tif", "ssd/Scans/exports/x.jpg")
        val f = folders()
        f.ask("${ssd.root}/Scans", whole = true)
        settle()
        assertEquals(listOf("Roll 2", "Roll 10", "Years"), names(f.shelf?.folders))
        assertEquals(listOf("loose.tif"), names(f.shelf?.photos))
        val roll = f.glances.getValue("${ssd.root}/Scans/Roll 2")
        assertEquals(2 to listOf("a2.nef", "a10.nef"), roll.photos to names(roll.first))
        assertEquals(1, f.glances.getValue("${ssd.root}/Scans/Years").folders)
        // Twin: with no photo beside it, a folder named exports is a folder like any other.
        lay("ssd/Alone/exports/x.jpg")
        f.go("${ssd.root}/Alone")
        settle()
        assertEquals(listOf("exports"), names(f.shelf?.folders))
    }

    /** The folder touched is known at once, for its row to answer, until it is read. */
    @Test
    fun theFolderAskedIsToldUntilItIsRead() = runTest {
        lay("ssd/Scans/Roll 2/a2.nef")
        val f = folders()
        f.ask("${ssd.root}/Scans", whole = true)
        settle()
        assertEquals(null, f.asked)
        val to = "${ssd.root}/Scans/Roll 2"
        f.go(to)
        assertEquals(to to "${ssd.root}/Scans", f.asked to f.shelf?.path)
        settle()
        assertEquals(null to to, f.asked to f.shelf?.path)
        // Twin: put away while it is read, none is waited for any more.
        f.go("${ssd.root}/Scans")
        f.close()
        assertEquals(null, f.asked)
    }

    @Test
    fun thePhonesOwnCameraLaysItsLatestFirstAndACardsStaysAsShot() = runTest {
        lay("phone/DCIM/Camera/IMG_1.jpg", "phone/DCIM/Camera/IMG_2.jpg", "ssd/DCIM/100/P1.rw2", "ssd/DCIM/100/P2.rw2", "phone/Android/data/x.jpg")
        val f = folders()
        f.ask("${phone.root}/DCIM/Camera", whole = false)
        settle()
        assertEquals(listOf("IMG_2.jpg", "IMG_1.jpg"), names(f.shelf?.photos))
        f.go("${ssd.root}/DCIM/100")
        settle()
        assertEquals(listOf("P1.rw2", "P2.rw2"), names(f.shelf?.photos))
        f.go(phone.root)
        settle()
        assertEquals(listOf("DCIM"), names(f.shelf?.folders))
    }

    @Test
    fun backLetsThePicksGoThenClimbsToTheDisksRootAndNoFurther() = runTest {
        lay("ssd/Scans/Roll/a.nef", "ssd/Scans/Roll/b.nef")
        val f = folders()
        f.ask("${ssd.root}/Scans/Roll", whole = true)
        settle()
        f.pick("${ssd.root}/Scans/Roll/b.nef")
        f.pick("${ssd.root}/Scans/Roll/a.nef")
        assertEquals(listOf("a.nef", "b.nef"), names(f.chosen()))
        assertTrue(f.up())
        assertEquals("${ssd.root}/Scans/Roll" to emptySet<String>(), f.shelf?.path to f.picked)
        assertTrue(f.up())
        settle()
        assertEquals("${ssd.root}/Scans", f.shelf?.path)
        assertTrue(f.up())
        settle()
        assertEquals(ssd.root, f.shelf?.path)
        assertFalse(f.deep || f.up())
    }

    @Test
    fun aFolderGoneOpensTheOneOverItAndADiskGoneSaysSoUntilItIsBack() = runTest {
        lay("ssd/Scans/Roll/a.nef", "phone/Download/b.jpg")
        val f = folders()
        f.ask("${ssd.root}/Scans/Moved/away", whole = true)
        settle()
        assertEquals("${ssd.root}/Scans" to false, f.shelf?.path to f.shelf?.out)
        disks = listOf(phone)
        f.look()
        settle()
        assertTrue(f.shelf!!.out && f.drive!!.out)
        assertEquals(listOf("SSD", "Téléphone"), f.drives.map { it.name })
        disks = listOf(ssd, phone)
        f.look()
        settle()
        assertEquals(false to listOf("Roll"), f.shelf?.out to names(f.shelf?.folders))
        assertEquals(listOf(ssd, phone), f.drives)
    }

    @Test
    fun anotherDiskPluggedInKeepsThePicks() = runTest {
        lay("ssd/Roll/a.nef", "ssd/Roll/b.nef", "ssd/Roll/c.nef", "ssd/Other/a.nef")
        val f = folders()
        f.ask("${ssd.root}/Roll", whole = true)
        settle()
        listOf("a", "b", "c").forEach { f.pick("${ssd.root}/Roll/$it.nef") }
        File(top, "ssd/Roll/b.nef").delete()
        disks = listOf(ssd, phone, Drive("Card", File(top, "card").path))
        f.look()
        settle()
        assertEquals(3, f.drives.size)
        assertEquals(listOf("a.nef", "c.nef"), names(f.chosen()))
        // Twin: another folder takes none of them.
        f.go("${ssd.root}/Other")
        settle()
        assertEquals(emptySet<String>(), f.picked)
    }

    @Test
    fun onlyWhatIsInSightIsReadOnceAndAFileWithNoPictureIsNotAskedAgain() = runTest {
        lay(*Array(60) { "ssd/Roll/p${it + 1}.nef" })
        drawn = { if (it.endsWith("/p2.nef")) null else placeholder(36, 24) }
        val f = folders()
        f.ask("${ssd.root}/Roll", whole = true)
        settle()
        assertEquals("nothing in sight yet, nothing read", emptyList<String>(), asked)
        f.sight(f.shelf!!.photos.take(9))
        settle()
        assertEquals((1..9 + SINGLE_REACH).map { "p$it.nef" }.toSet(), names(asked).toSet())
        assertEquals("each once", asked.size, asked.toSet().size)
        assertEquals("p1.nef", names(asked).first())
        assertEquals(8 + SINGLE_REACH, f.pictures.size)
        f.close()
        f.sight(f.shelf!!.photos.takeLast(9))
        settle()
        assertEquals("put away, it reads nothing more", 9 + SINGLE_REACH, asked.size)
        f.forget()
        assertTrue(f.pictures.isEmpty() && f.shelf == null)
    }

    @Test
    fun aCamerasFolderOfThousandsIsSortedAsNamesAre() {
        val names = (1..5000).map { "/x/IMG_$it.jpg" }
        assertEquals(names, Natural.files(names.shuffled()))
        assertEquals(names.take(200), names.take(200).shuffled().sortedWith(Natural))
    }
}
