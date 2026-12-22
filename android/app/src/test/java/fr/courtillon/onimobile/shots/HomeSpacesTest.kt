package fr.courtillon.onimobile.shots

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Space
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.HomeState
import fr.courtillon.onimobile.ui.Turning
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Home's words and its page say one space: a tab taken turns the page, whatever the finger was doing or does next. */
class HomeSpacesTest {
    private val capture = Capture()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = capture,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    /** Home's pager on the rolls, `hand` played on it, then left to rest: the space the words say and the page in sight. */
    private fun played(hand: suspend (RollModel, PagerState) -> Unit): Pair<Space, Space> {
        val m = model(paparazzi.context, step = Step.HOME)
        val home = HomeState(PagerState(Space.ROLLS.ordinal) { Space.entries.size }, LazyGridState(), LazyGridState())
        m.space = Space.ROLLS
        var done = false
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                Turning(m, remember { home })
                HorizontalPager(home.pager, Modifier.fillMaxSize()) { Box(Modifier.fillMaxSize()) }
                LaunchedEffect(Unit) {
                    frames(3)
                    hand(m, home.pager)
                    done = true
                }
            }
        }
        paparazzi.gif(view, "", 0, RUN, FPS)
        assertTrue("the hand was not played whole", done)
        return m.space to Space.entries[home.pager.currentPage]
    }

    @Test
    fun aTabTakenTurnsThePage() {
        assertEquals(Space.PHOTOS to Space.PHOTOS, played { m, _ -> m.space = Space.PHOTOS })
    }

    @Test
    fun aTurnTheFingerTakesBackLeavesTheWordsOnThePageInSight() {
        assertEquals(Space.ROLLS to Space.ROLLS, played { m, pager -> takenBack(m, pager) })
    }

    @Test
    fun theTabTakenAgainAfterwardsStillTurns() {
        val end = played { m, pager ->
            takenBack(m, pager)
            frames(3)
            m.space = Space.PHOTOS
        }
        assertEquals(Space.PHOTOS to Space.PHOTOS, end)
    }

    @Test
    fun aTabTakenWhileASwipeSettlesElsewhereWins() {
        val end = played { m, pager ->
            coroutineScope {
                val swipe = launch { pager.animateScrollToPage(Space.PHOTOS.ordinal) }
                frames(2)
                assertEquals("the swipe goes to the photos", Space.PHOTOS.ordinal, pager.targetPage)
                m.space = Space.ROLLS
                swipe.join()
            }
        }
        assertEquals(Space.ROLLS to Space.ROLLS, end)
    }

    /** The photos' tab taken, then the page caught by a finger on its way and drawn back whence it came. */
    private suspend fun takenBack(m: RollModel, pager: PagerState) {
        m.space = Space.PHOTOS
        frames(4)
        assertTrue("the turn is not on its way", pager.isScrollInProgress && pager.currentPageOffsetFraction != 0f)
        pager.scroll(MutatePriority.UserInput) {
            frames(1)
            scrollBy(-10_000f)
        }
    }

    private suspend fun frames(n: Int) = repeat(n) { withFrameNanos {} }

    private companion object {
        const val RUN = 1500L
        const val FPS = 30
    }
}
