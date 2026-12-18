package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Roll

/** The snapshot a cold launch lays the editor from, the cover's counts, and how a snapshot meets the roll opened. */
class SnapshotTest {
    private val photos = (1..6).map { "IMG_$it.CR3" } + "IMG_flat.CR3"
    private val roll = Roll("2024-11 Portra 400", photos, photos.map { true }, null, Film.COLOUR, "portra400", "Portra 400")

    @Test
    fun aSnapshotReadsBackAsTheRollItWasWrittenFrom() = alone {
        val kept = Snapshot(roll, 6, 3, 4, listOf(3, 0, 1), listOf(1, 2, 4, 5))
        assertEquals(kept, Snapshot.of(kept.json()))
        // A roll never prepared keeps no film nor stock, and no flat-field.
        val bare = Snapshot(roll.copy(prepared = photos.map { false }, film = null, stock = null, stockName = null), null, 0, 1, listOf())
        assertEquals(bare, Snapshot.of(bare.json()))
        assertEquals(false, bare.ready)
        // Twin: another open photo is another snapshot.
        assertNotEquals(kept, Snapshot.of(kept.copy(index = 2).json()))
    }

    @Test
    fun aPartialOrForeignFileRestoresNothing() = alone {
        val whole = Snapshot(roll, 6, 3, 4, listOf(3)).json()
        assertNull(Snapshot.of(whole.dropLast(8)))
        assertNull(Snapshot.of(""))
        assertNull(Snapshot.of("""{"name":"x","photos":[],"prepared":[],"index":0,"tileIndices":[]}"""))
        // An open photo or a tile past the roll's end is no snapshot of it.
        assertNull(Snapshot.of(whole.replace("\"index\":3", "\"index\":9")))
        assertNull(Snapshot.of(whole.replace("\"tileIndices\":[3]", "\"tileIndices\":[12]")))
    }

    @Test
    fun theCoverReadsTwoFieldsAndFive() = alone {
        assertEquals(Meta(24, 24), Meta.of("24;24"))
        assertEquals(Meta(23, 20, 24, 11, 12), Meta.of("23;20;24;11;12"))
        assertEquals("23;20;24;11;12", Meta(23, 20, 24, 11, 12).text())
        // The destructuring the home screen reads stays count, then ready.
        val (count, ready) = Meta.of("23;20;24;11;12")!!
        assertEquals(23 to 20, count to ready)
        assertNull(Meta.of("24;24;3"))
        assertNull(Meta.of("24;x"))
        assertNull(Meta.of(null))
    }

    @Test
    fun theSamePhotosKeepTheRestoredTiles() = alone {
        assertEquals(Meeting.Same, meet(roll, 3, roll.copy(prepared = photos.map { it != "IMG_2.CR3" })))
        // A photo added before the open one moves it: the strip is laid again on it.
        val added = roll.copy(photos = listOf("IMG_0.CR3") + photos, prepared = listOf(true) + roll.prepared)
        assertEquals(Meeting.Moved(4), meet(roll, 3, added))
        // The open photo gone, or the folder emptied: not the roll left.
        val gone = roll.copy(photos = photos - "IMG_4.CR3", prepared = roll.prepared.drop(1))
        assertEquals(Meeting.Gone, meet(roll, 3, gone))
        assertEquals(Meeting.Gone, meet(roll, 3, roll.copy(photos = listOf(), prepared = listOf())))
        // A roll restored on its opening wait has no photo to find; a plain open restores nothing.
        assertEquals(Meeting.Moved(null), meet(roll, null, gone))
        assertEquals(Meeting.Moved(null), meet(null, null, roll))
    }
}
