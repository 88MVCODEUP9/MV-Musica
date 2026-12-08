package br.com.mvmusica.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date

@Entity(tableName = "songs")
data class Song(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    /** A content:// URI for public audio; file:// is retained only for legacy downloads. */
    val path: String,
    val addedDate: Date,
    @ColumnInfo(defaultValue = "0") val durationMs: Long = 0L,
    val artworkUri: String? = null,
    @ColumnInfo(defaultValue = "0") val isFavorite: Boolean = false,
    @ColumnInfo(defaultValue = "0") val lastPlayedAt: Long = 0L
) {
    /**
     * True when the row is a MP3 downloaded by this app ("download:<file name>").
     * Computed, not a column, so Room ignores it: it only exists to let the UI and
     * the repositories tell "my downloads" apart from the device's own music.
     */
    val isDownload: Boolean get() = id.startsWith(DOWNLOAD_ID_PREFIX)

    companion object {
        const val DOWNLOAD_ID_PREFIX = "download:"

        /**
         * Library, search and home only list songs longer than this (1 min 20 s), which
         * hides notification sounds and voice notes. One value, used everywhere.
         */
        const val MIN_LISTED_DURATION_MS = 80_000L
    }
}
