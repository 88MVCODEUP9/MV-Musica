package br.com.mvmusica.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    fun getAllSongs(): Flow<List<Song>>

    @Query("SELECT * FROM songs WHERE durationMs > :minimumDuration ORDER BY title COLLATE NOCASE ASC")
    fun getPlayableSongs(minimumDuration: Long = 80_000L): Flow<List<Song>>

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 12")
    fun getRecentlyPlayed(): Flow<List<Song>>

    @Query("SELECT * FROM songs WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun getFavorites(): Flow<List<Song>>

    @Query("SELECT * FROM songs WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' ORDER BY title COLLATE NOCASE ASC")
    fun search(query: String): Flow<List<Song>>

    /** Downloads only ("download:" rows), newest first. Used by the "Meus MP3" page. */
    @Query("SELECT * FROM songs WHERE id LIKE 'download:%' ORDER BY addedDate DESC")
    fun observeDownloadedSongs(): Flow<List<Song>>

    /**
     * One-shot read of every download row. Pruning uses it to compare the
     * database against the filesystem without keeping an observer alive.
     */
    @Query("SELECT * FROM songs WHERE id LIKE 'download:%'")
    suspend fun getDownloadedSongs(): List<Song>

    /** Rows that came from MediaStore (the device's own music), not from downloads. */
    @Query("SELECT * FROM songs WHERE id LIKE 'device:%'")
    suspend fun getDeviceSongs(): List<Song>

    /** Insert-only (never replaces): replacing would cascade-delete playlist links. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNewSongs(songs: List<Song>)

    @Update
    suspend fun updateSongs(songs: List<Song>)

    /**
     * Re-downloads must not replace the row: REPLACE deletes it first and cascades
     * into playlist_song_cross_ref. Updates only file metadata, keeping the user's
     * favorite flag, lastPlayedAt, addedDate and any existing artwork.
     */
    @Query(
        "UPDATE songs SET path = :path, title = :title, artist = :artist, " +
            "durationMs = :durationMs, artworkUri = COALESCE(:artworkUri, artworkUri) WHERE id = :id"
    )
    suspend fun updateDownloadedSongFile(
        id: String,
        path: String,
        title: String,
        artist: String,
        durationMs: Long,
        artworkUri: String?
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSong(song: Song)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSongs(songs: List<Song>)

    @Update
    suspend fun updateSong(song: Song)

    /** Atomic flips: two fast taps (or a favorite + play) must not use a stale row. */
    @Query("UPDATE songs SET isFavorite = CASE WHEN isFavorite = 1 THEN 0 ELSE 1 END WHERE id = :id")
    suspend fun toggleFavorite(id: String)

    @Query("UPDATE songs SET lastPlayedAt = :time WHERE id = :id")
    suspend fun markPlayed(id: String, time: Long)

    @Query("DELETE FROM songs WHERE id = :id")
    suspend fun deleteSong(id: String)

    /** Reads a single row; used to confirm that a delete really removed it. */
    @Query("SELECT * FROM songs WHERE id = :id LIMIT 1")
    suspend fun getSongById(id: String): Song?
}
