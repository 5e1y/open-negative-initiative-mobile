package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where an open goes, with no model and no engine: a fake engine counting each folder's photos. */
class RouteTest {
    private val asked = mutableListOf<String>()

    /** An engine that finds `photos[path]` photos in a folder, and opens anything it is asked. */
    private fun route(path: String, look: Look, photos: Map<String, Int>) = runBlocking {
        route(path, { look }, { p -> asked += p; photos[p] ?: 0 }) { it }
    }

    private fun look(exports: Boolean = false, inner: List<String> = emptyList()) = Look(exports, inner, emptyMap())

    @Test
    fun anExportsFolderOpensItsRollBeforeTheEngineSeesIt() = alone {
        // The engine would open the exports' JPEGs as a roll: the parent is opened first, the exports never.
        val way = route("/s/Portra/exports", look(exports = true), mapOf("/s/Portra/exports" to 23, "/s/Portra" to 24))
        assertEquals(Route.Open("/s/Portra", 24, Fix.Exports), way)
        assertEquals(listOf("/s/Portra"), asked)
    }

    @Test
    fun aFolderOfPhotosOpensAsItIs() = alone {
        assertEquals(Route.Open("/s/Portra", 24, null), route("/s/Portra", look(inner = listOf("a", "b")), mapOf("/s/Portra" to 24)))
    }

    @Test
    fun theOneRollInsideOpensWithANotice() = alone {
        assertEquals(Route.Open("/s/Scans/Portra", 24, Fix.Inner("Portra")), route("/s/Scans", look(inner = listOf("Portra")), mapOf("/s/Scans/Portra" to 24)))
        assertEquals(listOf("/s/Scans", "/s/Scans/Portra"), asked)
    }

    @Test
    fun severalRollsInsideAreASlip() = alone {
        assertEquals(Route.Rolls(3), route("/s/Scans", look(inner = listOf("a", "b", "c")), emptyMap()))
    }

    @Test
    fun nothingReadableIsASlipWithWhatWasFound() = alone {
        val seen = look()
        assertEquals(Route.Empty(seen), route("/s/Docs", seen, emptyMap()))
    }

    @Test
    fun aRefusalEndsTheRoute() = alone {
        val way = runBlocking { route("/s/Gone", { look() }, { _: String -> null as Int? }) { it } }
        assertEquals(Route.Refused, way)
    }
}
