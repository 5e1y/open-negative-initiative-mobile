package fr.courtillon.onimobile.shots

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import fr.courtillon.onimobile.roll.Drive
import fr.courtillon.onimobile.roll.Folders
import fr.courtillon.onimobile.roll.PRINT_SIDE
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.FolderSheet
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.io.File

/** ONI's own chooser of a roll or a photo over Home: the rolls of a disk, a roll's photos, some picked, a disk gone. */
abstract class FolderShots(private val suffix: String, device: DeviceConfig) {
    @get:Rule
    val paparazzi = paparazzi("fr", device)

    private val top = File(scratch, "folders$suffix").absoluteFile
    private val ssd = Drive("SSD", File(top, "ssd").path)
    private val phone = Drive("Téléphone", File(top, "phone").path, own = true)
    private val scope = CoroutineScope(Dispatchers.Unconfined + Job())

    @After
    fun after() {
        scope.cancel()
        top.deleteRecursively()
        done()
    }

    private var asleep = false
    private val slow = object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            if (!asleep) block.run()
        }
    }

    private val filled = listOf("2026-11-02 Portra 400" to 36, "2026-10-19 Gold 200" to 24, "2026-10-02 Candido 400" to 17, "Mariage de Jeanne et Paul, seconde pellicule" to 38)

    /** The chooser at `at` on the disk, its pictures made up: scans in their orange mask, a roll already converted. */
    protected fun shot(name: String, at: String, whole: Boolean = true, disks: List<Drive> = listOf(ssd, phone), read: Int = 24, begun: Folders.() -> Unit = {}) {
        for ((roll, n) in filled) repeat(n) { File(ssd.root, "Scans/$roll/DSC_${100 + it}.NEF").run { parentFile!!.mkdirs(); createNewFile() } }
        File(ssd.root, "Scans/Archives/2025").mkdirs()
        // A disk `asleep` answers nothing asked from then on; a photo past the `read` ones is never given.
        val f = Folders(scope, slow, { disks }) { if (read < 24) awaitCancellation() else null }
        f.ask(File(ssd.root, at).path, whole)
        val shown = f.shelf!!
        for (path in shown.photos.take(read) + shown.folders.flatMap { f.glances[it]?.first.orEmpty() }) {
            f.pictures[path] = toned(scene(PRINT_SIDE, PRINT_SIDE * 2 / 3, path.hashCode() and 0x3F), mono = false, negative = "Gold" !in path)
        }
        f.begun()
        val m = model(paparazzi.context, step = Step.HOME)
        // Its rise, then its pictures' fade.
        paparazzi.settled("folders_$name$suffix", SETTLES) { Over(m, f) }
    }

    @Composable
    private fun Over(m: RollModel, f: Folders) {
        Home(m)
        FolderSheet(f) {}
    }

    @Test
    fun disk() = shot("rolls", "Scans")

    @Test
    fun roll() = shot("roll", "Scans/${filled[1].first}")

    /** A folder touched on a disk asleep. */
    @Test
    fun asked() = shot("asked", "Scans") {
        asleep = true
        go(shelf!!.folders[2])
    }

    /** A folder just opened on a slow disk: seven photos given, three being read. */
    @Test
    fun reading() = shot("reading", "Scans/${filled[0].first}", read = 7)

    @Test
    fun picking() = shot("picking", "Scans/${filled[0].first}") { shelf!!.photos.let { p -> listOf(1, 4, 5).forEach { pick(p[it]) } } }

    @Test
    fun unplugged() = shot("unplugged", "Scans", disks = listOf(phone))
}


class FolderShotsTest : FolderShots("", phone("fr"))

class FolderLargeTypeShotsTest : FolderShots("_large", phone("fr").copy(fontScale = 2f))

class FolderSideShotsTest : FolderShots("_side", phoneOnItsSide("fr"))
