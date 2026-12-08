package br.com.mvmusica

import br.com.mvmusica.data.local.Song
import br.com.mvmusica.ui.playback.liveVersionOf
import br.com.mvmusica.ui.playback.queueFor
import br.com.mvmusica.ui.playback.startIndexOf
import org.junit.Assert.*
import org.junit.Test
import java.util.Date

class PlaybackQueueTest {
    private fun song(id: String, favorite: Boolean = false) =
        Song(id, "Título $id", "Artista", "content://media/$id", Date(0), isFavorite = favorite)

    private val queue = listOf(song("a"), song("b"), song("c"))

    @Test fun startsAtTheTappedSong() {
        assertEquals(0, startIndexOf(queue, song("a")))
        assertEquals(2, startIndexOf(queue, song("c")))
    }

    @Test fun matchesBySongIdNotByTheWholeRow() {
        assertEquals(1, startIndexOf(queue, song("b", favorite = true)))
    }

    @Test fun aSongOutsideTheQueueStartsFromTheFirstItem() {
        assertEquals(0, startIndexOf(queue, song("zzz")))
        assertEquals(0, startIndexOf(emptyList(), song("a")))
    }

    @Test fun tappedSongIsAlwaysTheFirstItemOfTheLoadedQueue() {
        assertEquals(listOf("a", "b", "c"), queueFor(song("a"), queue).map { it.id })
        val notYetInLibrary = song("new")
        assertEquals("new", queueFor(notYetInLibrary, queue).first().id)
        assertEquals(0, startIndexOf(queueFor(notYetInLibrary, queue), notYetInLibrary))
        assertEquals(listOf("new"), queueFor(notYetInLibrary, emptyList()).map { it.id })
    }

    @Test fun liveVersionPicksUpFavoriteChanges() {
        val snapshot = song("b", favorite = false)
        val fresh = listOf(song("a"), song("b", favorite = true))
        assertTrue(liveVersionOf(snapshot, fresh)!!.isFavorite)
    }

    @Test fun liveVersionFallsBackToTheSnapshotAndHandlesNull() {
        val snapshot = song("gone")
        assertSame(snapshot, liveVersionOf(snapshot, queue))
        assertNull(liveVersionOf(null, queue))
    }
}
