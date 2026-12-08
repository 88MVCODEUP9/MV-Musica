package br.com.mvmusica

import br.com.mvmusica.data.provider.YoutubeShare
import org.junit.Assert.*
import org.junit.Test

class YoutubeShareTest {
    @Test fun extractsVideoLinksFromSharedText() {
        listOf("https://youtu.be/abc?si=123", "https://www.youtube.com/watch?v=abc&list=123", "https://music.youtube.com/watch?v=abc", "https://m.youtube.com/shorts/abc", "https://youtube.com/live/abc").forEach { url ->
            assertEquals(url, YoutubeShare.extract("Ouça esta música: $url"))
        }
        assertEquals("https://youtu.be/abc", YoutubeShare.extract("Título (https://youtu.be/abc)."))
    }
    @Test fun rejectsOtherHostsAndNonVideoPages() {
        listOf("https://youtube.com.evil.org/watch?v=x", "https://evil.org/youtube.com/watch?v=x", "https://youtube.com/", "https://youtube.com/watch?list=x", "https://youtu.be/", "sem link").forEach {
            assertNull(YoutubeShare.extract(it))
        }
    }
}
