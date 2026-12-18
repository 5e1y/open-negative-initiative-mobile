package fr.courtillon.onimobile

import fr.courtillon.onimobile.roll.Step
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A roll with a photo open is one scene, Home a peek over its editor; the editor is that scene whether its photo is open
 * or still awaited, so a restored editor is never laid again as its photo lands. Every other step keeps its own.
 */
class SceneTest {
    @Test
    fun homeOverAnOpenPhotoIsTheRoll() = assertEquals(Scene.ROLL, sceneOf(Step.HOME, hasPhoto = true))

    @Test
    fun homeWithNoPhotoIsHome() = assertEquals(Scene.HOME, sceneOf(Step.HOME, hasPhoto = false))

    @Test
    fun theEditorIsTheRoll() {
        assertEquals(Scene.ROLL, sceneOf(Step.EDITOR, hasPhoto = true))
        assertEquals(Scene.ROLL, sceneOf(Step.EDITOR, hasPhoto = false))
    }

    @Test
    fun aRollStillToPrepareOpensOnItsOwn() = assertEquals(Scene.OPENING, sceneOf(Step.OPENING, hasPhoto = false))

    @Test
    fun prepareStepsKeepTheirOwn() {
        for (photo in listOf(true, false)) {
            assertEquals(Scene.FILM, sceneOf(Step.FILM, photo))
            assertEquals(Scene.WINDOW, sceneOf(Step.WINDOW, photo))
            assertEquals(Scene.PREPARING, sceneOf(Step.PREPARING, photo))
        }
    }
}
