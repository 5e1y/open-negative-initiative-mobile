package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * The folder look reads what the engine reads: its extensions are `IMAGE_EXTENSIONS` of the Rust repository, and the
 * exports folder it steps out of is the one the engine's export writes. Skipped where the Rust repository is not beside.
 */
class LookParityTest {
    /** The Rust repository: `ONI_RS`, else checked out next to this one. */
    private val rust = (System.getenv("ONI_RS")?.let(::File) ?: File("../../../open-negative-initiative-rs")).takeIf { it.isDirectory }

    @Test
    fun theLookReadsWhatTheEngineReads() = alone {
        assumeTrue("the Rust repository is not beside this one", rust != null)
        val library = File(rust, "crates/oni-library/src/library.rs").readText()
        val list = Regex("""IMAGE_EXTENSIONS: &\[&str] = &\[(.*?)];""", RegexOption.DOT_MATCHES_ALL).find(library)
        assertTrue("IMAGE_EXTENSIONS not found", list != null)
        val engine = Regex("\"([^\"]+)\"").findAll(list!!.groupValues[1]).map { it.groupValues[1] }.toSet()
        assertEquals(engine, READABLE)
        val export = File(rust, "crates/oni-mobile-ffi/src/export.rs").readText()
        assertTrue("the engine exports elsewhere than `$EXPORTS`", export.contains("folder.join(\"$EXPORTS\")"))
    }
}
