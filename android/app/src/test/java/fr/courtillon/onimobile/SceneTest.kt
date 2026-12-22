package fr.courtillon.onimobile

import fr.courtillon.onimobile.roll.Step
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A roll with a photo open is one scene, Home a peek over its editor; the editor is that scene whether its photo is open
 * or still awaited, so a restored editor is never laid again as its photo lands. Every other step keeps its own.
 */
class SceneTest {
    /** Home, its grids and the editor are one scene, whether a photo is open or not: a tile grows into the editor. */
    @Test
    fun homeAndTheEditorAreOne() {
        assertEquals(Scene.ROLL, sceneOf(Step.HOME))
        assertEquals(Scene.ROLL, sceneOf(Step.EDITOR))
    }

    @Test
    fun everyOtherStepKeepsItsOwn() {
        assertEquals(Scene.OPENING, sceneOf(Step.OPENING))
        assertEquals(Scene.FILM, sceneOf(Step.FILM))
        assertEquals(Scene.WINDOW, sceneOf(Step.WINDOW))
        assertEquals(Scene.PREPARING, sceneOf(Step.PREPARING))
    }
}
