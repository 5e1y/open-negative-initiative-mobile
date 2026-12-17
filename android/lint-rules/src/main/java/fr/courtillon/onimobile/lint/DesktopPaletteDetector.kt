package fr.courtillon.onimobile.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiMember
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UImportStatement
import org.jetbrains.uast.UQualifiedReferenceExpression
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.jetbrains.uast.UVariable
import org.jetbrains.uast.toUElementOfType
import org.jetbrains.uast.tryResolve
import kotlin.math.max
import kotlin.math.min

/**
 * The desktop's palette (`Tokens.Palette`, canvas #1B1B1B) or a teal token read outside `ds/DS.kt`: told by what a
 * reference resolves to, not its spelling, and a token's teal by its value followed through the tokens it is bound to.
 */
class DesktopPaletteDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UQualifiedReferenceExpression::class.java, USimpleNameReferenceExpression::class.java, UImportStatement::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler? {
        if (context.file.invariantSeparatorsPath.endsWith(BINDER)) return null
        return object : UElementHandler() {
            // `Tokens.Palette` names the class in its selector; `Palette.x` after an import, in its receiver.
            override fun visitQualifiedReferenceExpression(node: UQualifiedReferenceExpression) {
                val receiver = node.receiver as? USimpleNameReferenceExpression
                if (palette(node.resolve()) || palette(receiver?.resolve())) report(context, node)
            }

            // Every name read, bare or as a selector, once: `Studio.Canvas.windowInk` is caught at `windowInk`.
            override fun visitSimpleNameReferenceExpression(node: USimpleNameReferenceExpression) {
                if (teal(node.resolve())) {
                    context.report(TEAL, node, context.getLocation(node), "${node.identifier} is a teal, the desktop's measuring ink; the phone measures in white")
                }
            }

            override fun visitImportStatement(node: UImportStatement) {
                val named = node.resolve()
                if (palette(named) || (named as? PsiMember)?.containingClass?.qualifiedName == PALETTE) report(context, node)
            }
        }
    }

    private fun palette(e: PsiElement?) = (e as? PsiClass)?.qualifiedName == PALETTE

    private fun report(context: JavaContext, node: UElement) =
        context.report(ISSUE, node, context.getLocation(node), "Tokens.Palette is the desktop's palette (canvas #1B1B1B); read DS.Colour")

    /** Whether `e` is a token of the design system's package whose colour is a teal. */
    private fun teal(e: PsiElement?): Boolean {
        val owner = (e as? PsiMember)?.containingClass?.qualifiedName ?: return false
        if (!owner.startsWith(PACKAGE)) return false
        return argb(e)?.let(::isTeal) == true
    }

    /** The colour a token holds, its literal or the token it is bound to followed, a few steps at most. */
    private fun argb(e: PsiElement?, depth: Int = 0): Long? {
        if (e == null || depth > 3) return null
        val value = e.navigationElement.toUElementOfType<UVariable>()?.uastInitializer ?: return null
        HEX.find(value.sourcePsi?.text ?: "")?.let { return it.groupValues[1].toLong(16) }
        // A token bound to another, maybe through `.copy(...)`: the receiver names it.
        val bound = (value as? UQualifiedReferenceExpression)?.takeIf { it.selector is UCallExpression }?.receiver ?: value
        return argb(bound.tryResolve(), depth + 1)
    }

    companion object {
        const val PALETTE = "fr.courtillon.onimobile.ds.Tokens.Palette"
        const val PACKAGE = "fr.courtillon.onimobile.ds."
        /** The one file that binds the phone's design system to the generated tokens. */
        const val BINDER = "fr/courtillon/onimobile/ds/DS.kt"
        private val HEX = Regex("""0x([0-9A-Fa-f]{8})""")

        /** A teal: a blue-green hue between 160° and 200°, saturated enough to read as a signal, not a muted ramp. */
        fun isTeal(argb: Long): Boolean {
            val (r, g, b) = Triple((argb shr 16 and 0xFF) / 255f, (argb shr 8 and 0xFF) / 255f, (argb and 0xFF) / 255f)
            val (hi, lo) = max(r, max(g, b)) to min(r, min(g, b))
            if (hi <= 0.15f || hi - lo < 0.5f * hi) return false
            val hue = when (hi) {
                r -> 60f * ((g - b) / (hi - lo)).mod(6f)
                g -> 60f * ((b - r) / (hi - lo) + 2f)
                else -> 60f * ((r - g) / (hi - lo) + 4f)
            }
            return hue in 160f..200f
        }

        val ISSUE: Issue = Issue.create(
            id = "DesktopPalette",
            briefDescription = "The desktop's palette read outside the design system",
            explanation = "`Tokens.Palette` is generated from the desktop's tokens, on a #1B1B1B canvas; the phone's " +
                "neutrals, inks and signals are `DS.Colour`, `DS.Ink` and `DS.Signal`, bound in `ds/DS.kt` alone.",
            category = Category.CORRECTNESS,
            priority = 8,
            severity = Severity.ERROR,
            implementation = Implementation(DesktopPaletteDetector::class.java, Scope.JAVA_FILE_SCOPE),
        )

        val TEAL: Issue = Issue.create(
            id = "DesktopTeal",
            briefDescription = "The desktop's measuring teal read outside the design system",
            explanation = "The desktop draws its measuring window in teal (`Studio.Canvas.windowInk`); the phone measures " +
                "in white (`DS.Ink.full`). A token whose colour is a teal is read in `ds/DS.kt` alone, so it cannot return.",
            category = Category.CORRECTNESS,
            priority = 8,
            severity = Severity.ERROR,
            implementation = Implementation(DesktopPaletteDetector::class.java, Scope.JAVA_FILE_SCOPE),
        )
    }
}
