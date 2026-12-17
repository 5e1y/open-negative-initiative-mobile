package fr.courtillon.onimobile.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API
import com.android.tools.lint.detector.api.Issue

/** The checks ONI's phone app runs on its own sources. */
class Registry : IssueRegistry() {
    override val issues: List<Issue> = listOf(DesktopPaletteDetector.ISSUE, DesktopPaletteDetector.TEAL)
    override val api: Int = CURRENT_API
    override val vendor: Vendor = Vendor(vendorName = "ONI", identifier = "oni-lint")
}
