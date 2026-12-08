package br.com.mvmusica.data.provider

import java.net.URI

/** Shared text is untrusted; only accept video URLs on YouTube hosts. */
object YoutubeShare {
    fun extract(text: String): String? = Regex("https?://[^\\s<>\"]+", RegexOption.IGNORE_CASE)
        .findAll(text).map { it.value.trimEnd('.', ',', ';', ')', ']', '}') }
        .firstOrNull { value ->
            runCatching {
                val uri = URI(value)
                val host = uri.host?.lowercase().orEmpty()
                val path = uri.path.orEmpty()
                (host == "youtu.be" && path.length > 1) ||
                    ((host == "youtube.com" || host.endsWith(".youtube.com")) &&
                        ((path == "/watch" && uri.rawQuery.orEmpty().split('&').any { it.startsWith("v=") && it.length > 2 }) ||
                            listOf("/shorts/", "/live/", "/embed/").any { path.startsWith(it) && path.length > it.length }))
            }.getOrDefault(false)
        }
}
