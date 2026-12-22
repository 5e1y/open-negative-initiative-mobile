package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every generated path, Trinil's and ONI's own, parses and keeps inside Trinil's live area. */
class TrinilPathsTest {
    @Test
    fun everyPathParsesWithinItsBox() {
        val paths = listOf(TrinilPaths::class.java, OniPaths::class.java).flatMap { it.declaredFields.toList() }
            .filter { it.type == String::class.java && java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .associate { it.name to it.get(null) as String }
        assertTrue(paths.size >= 50)
        paths.forEach { (name, path) -> assertTrue(name, within(path)) }
    }

    @Test
    fun aPathOutsideFails() = assertFalse(within("M30 30L40 40"))

    // Every segment's end, absolute (no Android Path on the JVM): a control point may lie outside a curve that does not.
    private fun within(path: String): Boolean {
        var x = 0f; var y = 0f; var sx = 0f; var sy = 0f
        val pts = mutableListOf<Pair<Float, Float>>()
        fun at(ax: Float, ay: Float) { x = ax; y = ay; pts += ax to ay }
        PathParser().parsePathString(path).toNodes().forEach { n ->
            when (n) {
                is PathNode.MoveTo -> { at(n.x, n.y); sx = x; sy = y }
                is PathNode.RelativeMoveTo -> { at(x + n.dx, y + n.dy); sx = x; sy = y }
                is PathNode.LineTo -> at(n.x, n.y)
                is PathNode.RelativeLineTo -> at(x + n.dx, y + n.dy)
                is PathNode.HorizontalTo -> at(n.x, y)
                is PathNode.RelativeHorizontalTo -> at(x + n.dx, y)
                is PathNode.VerticalTo -> at(x, n.y)
                is PathNode.RelativeVerticalTo -> at(x, y + n.dy)
                is PathNode.CurveTo -> at(n.x3, n.y3)
                is PathNode.RelativeCurveTo -> at(x + n.dx3, y + n.dy3)
                is PathNode.ReflectiveCurveTo -> at(n.x2, n.y2)
                is PathNode.RelativeReflectiveCurveTo -> at(x + n.dx2, y + n.dy2)
                is PathNode.QuadTo -> at(n.x2, n.y2)
                is PathNode.RelativeQuadTo -> at(x + n.dx2, y + n.dy2)
                is PathNode.ReflectiveQuadTo -> at(n.x, n.y)
                is PathNode.RelativeReflectiveQuadTo -> at(x + n.dx, y + n.dy)
                is PathNode.ArcTo -> at(n.arcStartX, n.arcStartY)
                is PathNode.RelativeArcTo -> at(x + n.arcStartDx, y + n.arcStartDy)
                PathNode.Close -> { x = sx; y = sy }
            }
        }
        return pts.isNotEmpty() && pts.all { (px, py) -> px in 1.5f..22.5f && py in 1.5f..22.5f }
    }
}
