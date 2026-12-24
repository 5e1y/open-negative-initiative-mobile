package fr.courtillon.onimobile.shots

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import fr.courtillon.onimobile.roll.Presence
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.RollRows
import fr.courtillon.onimobile.ds.Popover
import fr.courtillon.onimobile.ui.LocalCovers
import fr.courtillon.onimobile.ui.RollActs
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** A roll whose card is out, its cover kept from its last visit. */
private const val CARD = "/storage/1A2B-3C4D/DCIM/2024-12 Gold 200"

/** The home with rolls out of reach: the last one's card out, the next one's folder moved and never seen, the third there. */
private fun ghosts(context: Context): RollModel = model(context, step = Step.HOME).apply {
    val (live, moved) = rollFolders()
    getApplication<Application>().getSharedPreferences("roll", 0).edit().putString("meta:$CARD", "36;36").apply()
    rolls = listOf(CARD, moved, live)
    folder = CARD
    presence = mapOf(CARD to Presence.CARD_OUT, moved to Presence.MOVED, live to Presence.LIVE)
}

/** The covers the cache would hold, laid at once: the card's roll and the live one were left, the moved one never. */
@Composable
private fun Covered(m: RollModel, content: @Composable () -> Unit) {
    val tiles = listOf(placeholder(600, 400), placeholder(300, 200, grey = 0x60), placeholder(300, 200, grey = 0x98))
    val covers: (String) -> List<ImageBitmap> = { path -> if (m.presence[path] == Presence.MOVED) emptyList() else tiles }
    Screen { CompositionLocalProvider(LocalCovers provides covers, LocalInspectionMode provides true, content = content) }
}

/** Rolls out of reach on the home screen, a roll's own menu and a roll taken off, each held to one accent. */
class RollGhostsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { ghosts(paparazzi.context) }

    @After
    fun after() = done()

    /** A ghost hero dimmed under its disc, a sleeve for the roll never seen, a live card beside it. */
    @Test
    fun ghosts() {
        paparazzi.snapshot("home_ghosts") { Covered(m) { HomeScreen(m, {}, { _, _ -> }) } }
    }

    /** A ghost tapped: Le retrouver is the one accent, the open key a keycap under the scrim. */
    @Test
    fun ghostSheet() {
        paparazzi.snapshot("home_ghost_sheet") { Covered(m) { HomeScreen(m, {}, { _, _ -> }, gone = CARD) } }
    }

    /** The live roll held: lifted, the rest dimmed, the app's one menu grown from it, the pocket's dressing first. */
    @Test
    fun menu() {
        paparazzi.snapshot("home_menu") { Covered(m) { HomeScreen(m, {}, { _, _ -> }, acts = RollActs(files = { {} }, look = {}), menu = m.rolls.last()) } }
    }

    /** The held roll's infos unfolded in its menu: copied, sent, sent with every other prepared roll's. */
    @Test
    fun infos() {
        val prefs = m.getApplication<Application>().getSharedPreferences("roll", 0).edit()
        m.rolls.forEach { prefs.putString("meta:$it", "36;36") }
        prefs.apply()
        m.presence = m.rolls.associateWith { Presence.LIVE }
        paparazzi.snapshot("home_menu_infos") {
            Covered(m) { Popover(true, "", {}, anchor = { null }) { RollRows(m, m.rolls.last(), {}, infos = true) {} } }
        }
    }

    /** The moved roll taken off: the grid closed over it, its undo at the screen's foot. */
    @Test
    fun removed() {
        m.remove(m.rolls[1])
        paparazzi.snapshot("home_removed") { Covered(m) { HomeScreen(m, {}, { _, _ -> }) } }
    }
}

/** The same on a phone on its side: the sheet capped and centred, the undo under the rolls. */
class RollGhostsLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    private val m by lazy { ghosts(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun ghosts() {
        paparazzi.snapshot("home_ghosts_landscape") { Covered(m) { HomeScreen(m, {}, { _, _ -> }) } }
    }

    @Test
    fun ghostSheet() {
        paparazzi.snapshot("home_ghost_sheet_landscape") { Covered(m) { HomeScreen(m, {}, { _, _ -> }, gone = CARD) } }
    }

    @Test
    fun menu() {
        paparazzi.snapshot("home_menu_landscape") { Covered(m) { HomeScreen(m, {}, { _, _ -> }, acts = RollActs(files = { {} }, look = {}), menu = m.rolls.last()) } }
    }

    @Test
    fun removed() {
        m.remove(m.rolls[1])
        paparazzi.snapshot("home_removed_landscape") { Covered(m) { HomeScreen(m, {}, { _, _ -> }) } }
    }
}
