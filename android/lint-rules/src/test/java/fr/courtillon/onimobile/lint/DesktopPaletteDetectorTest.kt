package fr.courtillon.onimobile.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest
import com.android.tools.lint.checks.infrastructure.TestMode
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Issue

/** A screen reading the desktop's palette or a teal is an error; the design system's binder reading them is not. */
class DesktopPaletteDetectorTest : LintDetectorTest() {
    override fun getDetector(): Detector = DesktopPaletteDetector()

    override fun getIssues(): List<Issue> = listOf(DesktopPaletteDetector.ISSUE, DesktopPaletteDetector.TEAL)

    private val tokens = kotlin(
        """
        package fr.courtillon.onimobile.ds

        object Tokens {
            object Palette {
                val canvas = 0xFF1B1B1BL
            }
            object Radius {
                val card = 12
            }
        }
        """,
    ).indented()

    /** The generated studio tokens: the desktop's measuring teal, the accent and a muted cyan ramp. */
    private val studio = kotlin(
        """
        package fr.courtillon.onimobile.ds

        fun Color(argb: Long) = argb

        object Studio {
            object Canvas {
                val windowInk = Color(0xFF1ABC9C)
                val accent = Color(0xFF0A84FF)
                val cyan = Color(0xFF8CCFD6)
            }
        }
        """,
    ).indented()

    /** A file at `path` of package `pkg` reading `read`. */
    private fun screen(path: String, pkg: String, read: String) = kotlin(
        path,
        """
        package $pkg

        import fr.courtillon.onimobile.ds.Studio

        val ink = $read
        """,
    ).indented()

    private fun reading(path: String, pkg: String) = kotlin(
        path,
        """
        package $pkg

        import fr.courtillon.onimobile.ds.Tokens

        val ground = Tokens.Palette.canvas
        val card = Tokens.Radius.card
        """,
    ).indented()

    fun testAScreenReadingThePaletteIsOneError() {
        lint().files(tokens, reading("src/main/java/fr/courtillon/onimobile/ui/Home.kt", "fr.courtillon.onimobile.ui"))
            .allowMissingSdk()
            .run()
            .expectErrorCount(1)
            .expectContains("Tokens.Palette is the desktop's palette (canvas #1B1B1B); read DS.Colour")
    }

    fun testAnImportOfThePaletteIsAnError() {
        val imported = kotlin(
            "src/main/java/fr/courtillon/onimobile/ui/Home.kt",
            """
            package fr.courtillon.onimobile.ui

            import fr.courtillon.onimobile.ds.Tokens.Palette

            val ground = Palette.canvas
            """,
        ).indented()
        // Lint's alias mode adds a second import of it, a third error: the count holds for the file as written.
        lint().files(tokens, imported).allowMissingSdk().testModes(TestMode.DEFAULT).run().expectErrorCount(2)
    }

    fun testTheWindowsTealReadInAScreenIsAnError() {
        lint().files(studio, screen("src/main/java/fr/courtillon/onimobile/ui/Window.kt", "fr.courtillon.onimobile.ui", "Studio.Canvas.windowInk"))
            .allowMissingSdk()
            .run()
            .expectErrorCount(1)
            .expectContains("windowInk is a teal")
    }

    fun testATealBoundInTheDesignSystemIsStillATealOutsideIt() {
        val binder = kotlin(
            "src/main/java/fr/courtillon/onimobile/ds/DS.kt",
            """
            package fr.courtillon.onimobile.ds

            object DS {
                object WindowStyle {
                    val ink = Studio.Canvas.windowInk
                }
            }
            """,
        ).indented()
        val read = screen("src/main/java/fr/courtillon/onimobile/ui/Window.kt", "fr.courtillon.onimobile.ui", "fr.courtillon.onimobile.ds.DS.WindowStyle.ink")
        // The binder reads the teal cleanly; the screen reading what it bound is the one error.
        lint().files(studio, binder, read).allowMissingSdk().run().expectErrorCount(1).expectContains("ink is a teal")
    }

    fun testTheAccentAndAMutedCyanAreNoTeal() {
        val accent = screen("src/main/java/fr/courtillon/onimobile/ui/A.kt", "fr.courtillon.onimobile.ui", "Studio.Canvas.accent")
        val cyan = screen("src/main/java/fr/courtillon/onimobile/ui/C.kt", "fr.courtillon.onimobile.ui", "Studio.Canvas.cyan")
        lint().files(studio, accent, cyan).allowMissingSdk().run().expectClean()
        assertTrue(DesktopPaletteDetector.isTeal(0xFF1ABC9C) && DesktopPaletteDetector.isTeal(0xFF40C8E0))
        assertFalse(DesktopPaletteDetector.isTeal(0xFF0A84FF) || DesktopPaletteDetector.isTeal(0xFF8CCFD6))
    }

    fun testTheDesignSystemsBinderReadsItCleanly() {
        lint().files(tokens, reading("src/main/java/fr/courtillon/onimobile/ds/DS.kt", "fr.courtillon.onimobile.ds"))
            .allowMissingSdk()
            .run()
            .expectClean()
    }
}
