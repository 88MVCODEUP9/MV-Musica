package br.com.mvmusica

import br.com.mvmusica.data.local.Song
import br.com.mvmusica.data.repository.planDeviceSync
import org.junit.Assert.*
import org.junit.Test
import java.util.Date

/** Rules the library relies on; they protect favorites, playlists and the song filter. */
class LibraryRulesTest {
    private fun device(id: String, title: String = "t", favorite: Boolean = false, played: Long = 0) =
        Song("device:$id", title, "a", "content://media/$id", Date(0), 100_000L, null, favorite, played)

    @Test fun minimumListedDurationIsOneMinuteTwentySeconds() {
        // Library, search and home hide anything shorter. Changing it changes what users see.
        assertEquals(80_000L, Song.MIN_LISTED_DURATION_MS)
    }

    @Test fun syncKeepsFavoriteAndLastPlayedWhenNothingChanged() {
        val plan = planDeviceSync(listOf(device("1", favorite = true, played = 99)), listOf(device("1")))
        assertTrue(plan.toInsert.isEmpty() && plan.toUpdate.isEmpty() && plan.toDelete.isEmpty())
    }

    @Test fun syncKeepsFavoriteWhenMetadataChanges() {
        val plan = planDeviceSync(listOf(device("1", "velho", favorite = true, played = 99)), listOf(device("1", "novo")))
        val updated = plan.toUpdate.single()
        assertEquals("novo", updated.title)
        assertTrue(updated.isFavorite)
        assertEquals(99L, updated.lastPlayedAt)
    }

    @Test fun syncInsertsNewSongsAndRemovesDeletedOnes() {
        val plan = planDeviceSync(listOf(device("1"), device("2")), listOf(device("1"), device("3")))
        assertEquals(listOf("device:3"), plan.toInsert.map { it.id })
        assertEquals(listOf("device:2"), plan.toDelete)
    }

    @Test fun anEmptyScanNeverWipesTheLibrary() {
        // An empty result usually means "permission not granted", not "no music".
        val plan = planDeviceSync(listOf(device("1"), device("2")), emptyList())
        assertTrue(plan.toDelete.isEmpty())
    }
}
