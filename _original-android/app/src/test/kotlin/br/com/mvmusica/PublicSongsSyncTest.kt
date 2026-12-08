package br.com.mvmusica

import br.com.mvmusica.data.local.Song
import br.com.mvmusica.data.repository.planDeviceSync
import org.junit.Assert.*
import org.junit.Test
import java.util.Date

class PublicSongsSyncTest {
    private val song = Song("download:teste.mp3", "Teste", "Artista", "content://media/external/audio/media/42", Date(0))
    @Test fun rebuildsAfterReinstallationWithoutDuplicatingRows() {
        assertEquals(listOf(song), planDeviceSync(emptyList(), listOf(song)).toInsert)
        val plan = planDeviceSync(listOf(song), listOf(song))
        assertTrue(plan.toInsert.isEmpty())
        assertTrue(plan.toUpdate.isEmpty())
    }
    @Test fun preservesFavoritesAndPlaybackWhenPublicUriChanges() {
        val old = song.copy(isFavorite = true, lastPlayedAt = 123)
        val fresh = song.copy(path = "content://media/external/audio/media/50")
        assertEquals(listOf(fresh.copy(isFavorite = true, lastPlayedAt = 123)), planDeviceSync(listOf(old), listOf(fresh)).toUpdate)
    }
}
