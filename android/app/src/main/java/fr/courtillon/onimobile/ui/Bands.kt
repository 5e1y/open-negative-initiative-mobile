package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.toSize
import uniffi.oni_mobile_ffi.Bands
import kotlin.math.max

/**
 * The bands the interface lays over the photo's surface: what of `box` lies outside `stage`, the region left to the
 * photo, both in the same pixels, and what a sheet has `covered` of the stage's foot.
 */
internal fun bands(box: Rect, stage: Rect, covered: Float): Bands = Bands(
    max(0f, stage.left - box.left).toDouble(),
    max(0f, stage.top - box.top).toDouble(),
    max(0f, box.right - stage.right).toDouble(),
    max(0f, box.bottom - stage.bottom + covered).toDouble(),
)

/**
 * Where the photo's stage lies on the engine's surface, as the layout last placed them, in the surface's pixels: the
 * surface fills the editor and never changes size while a sheet rises or a column docks, only its bands do.
 */
@Stable
internal class Staged {
    private var boxAt: LayoutCoordinates? = null
    private var stageAt: LayoutCoordinates? = null

    var size by mutableStateOf(Size.Zero)
        private set
    var stage by mutableStateOf(Rect.Zero)
        private set
    /** What a sheet covers of the stage's foot, and whether it still moves. */
    var covered by mutableFloatStateOf(0f)
    var rising by mutableStateOf(false)

    fun box(at: LayoutCoordinates) {
        boxAt = at
        laid()
    }

    fun stage(at: LayoutCoordinates) {
        stageAt = at
        laid()
    }

    /** Read between the two, so a screen still scaling in moves neither: until both are laid the last place holds. */
    private fun laid() {
        val box = boxAt?.takeIf { it.isAttached } ?: return
        val inside = stageAt?.takeIf { it.isAttached } ?: return
        size = box.size.toSize()
        stage = box.localBoundingBoxOf(inside, clipBounds = false)
    }

    /** None until the surface and the stage are laid. */
    val bands: Bands? get() = if (size.isEmpty() || stage.isEmpty) null else bands(Rect(Offset.Zero, size), stage, covered)

    /** The stage's corner on the surface: a point of the stage is the engine's once moved by it. */
    val origin: Offset get() = stage.topLeft

    /** The stage clear of every band: where the photo is fitted. */
    val free: Rect get() = Rect(stage.left, stage.top, stage.right, max(stage.top, stage.bottom - covered))
}
