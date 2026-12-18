package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a roll's folder stands, told from its path, the folders there and the volumes mounted. */
class PresenceTest {
    private val own = "/storage/emulated/0"
    private val card = "/storage/1A2B-3C4D"

    private fun presence(path: String, there: Set<String>, mounted: Set<String>) = presenceOf(path, { it in there }, mounted)

    @Test
    fun aFolderThereIsLive() {
        val roll = "$own/DCIM/Roll"
        assertEquals(Presence.LIVE, presence(roll, setOf(roll), setOf(own)))
        // On a card too, whatever the volumes say: the folder read is the proof.
        assertEquals(Presence.LIVE, presence("$card/DCIM/Roll", setOf("$card/DCIM/Roll"), emptySet()))
    }

    @Test
    fun aFolderGoneFromThePhonesOwnStorageWasMoved() {
        assertEquals(Presence.MOVED, presence("$own/DCIM/Roll", setOf(own), setOf(own)))
        // Twin: the same folder gone from a card not mounted waits for its card.
        assertEquals(Presence.CARD_OUT, presence("$card/DCIM/Roll", setOf(own), setOf(own)))
    }

    @Test
    fun aCardNotMountedIsOut() {
        // Its volume not among the mounted, or its root gone though still listed.
        assertEquals(Presence.CARD_OUT, presence("$card/DCIM/Roll", setOf(card), setOf(own)))
        assertEquals(Presence.CARD_OUT, presence("$card/DCIM/Roll", emptySet(), setOf(own, card)))
    }

    @Test
    fun aFolderGoneFromAMountedCardWasMoved() {
        assertEquals(Presence.MOVED, presence("$card/DCIM/Roll", setOf(card), setOf(own, card)))
    }

    @Test
    fun aPathOutsideStorageIsNeverACard() {
        assertEquals(Presence.MOVED, presence("/data/rolls/Roll", emptySet(), emptySet()))
        assertEquals(Presence.MOVED, presence("/storage", emptySet(), emptySet()))
    }
}
