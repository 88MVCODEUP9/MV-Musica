package br.com.mvmusica

import br.com.mvmusica.data.repository.cleanPlaylistName
import br.com.mvmusica.ui.util.songCountLabel
import org.junit.Assert.*
import org.junit.Test

class PlaylistRulesTest {
    @Test fun blankNamesAreIgnored() {
        listOf("", "   ", "\n\t ").forEach { assertNull(cleanPlaylistName(it)) }
    }

    @Test fun namesAreTrimmedButOtherwiseKept() {
        assertEquals("Treino", cleanPlaylistName("  Treino  "))
        assertEquals("Rock & Roll 90's", cleanPlaylistName("Rock & Roll 90's"))
        assertEquals("a  b", cleanPlaylistName("a  b"))
    }

    @Test fun countLabelUsesSingularOnlyForOne() {
        assertEquals("0 músicas", songCountLabel(0))
        assertEquals("1 música", songCountLabel(1))
        assertEquals("2 músicas", songCountLabel(2))
        assertEquals("120 músicas", songCountLabel(120))
    }
}
