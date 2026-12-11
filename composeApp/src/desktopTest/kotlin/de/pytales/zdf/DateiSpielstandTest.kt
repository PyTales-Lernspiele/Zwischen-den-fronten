package de.pytales.zdf

import de.pytales.zdf.ui.state.DateiSpielstand
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DateiSpielstandTest {
    @Test
    fun neuerSpeicherLiestDieLetzteVollstaendigeFassung() {
        val verzeichnis = Files.createTempDirectory("zdf-test-")
        val ziel = verzeichnis.resolve("stand.json")
        try {
            val erster = DateiSpielstand(ziel)
            assertNull(erster.lesen())
            erster.schreiben("1914")
            erster.schreiben("1918 · Grüße von Käthe")
            assertEquals("1918 · Grüße von Käthe", DateiSpielstand(ziel).lesen())
            Files.list(verzeichnis).use { assertEquals(1L, it.count()) }
        } finally {
            Files.deleteIfExists(ziel)
            Files.deleteIfExists(verzeichnis)
        }
    }
}
