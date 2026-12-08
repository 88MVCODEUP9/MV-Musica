package br.com.mvmusica.data.repository

/**
 * The name a playlist is stored with, or null when the user typed nothing usable.
 * Same rule the app always had (blank names are ignored, the rest is trimmed),
 * now in one place so create and rename cannot disagree.
 */
fun cleanPlaylistName(raw: String): String? = raw.trim().takeIf { it.isNotEmpty() }
