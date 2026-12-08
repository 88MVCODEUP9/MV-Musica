package br.com.mvmusica.ui.util

/** "1 música" / "12 músicas" - the count label used by every list header. */
fun songCountLabel(count: Int): String = "$count ${if (count == 1) "música" else "músicas"}"
