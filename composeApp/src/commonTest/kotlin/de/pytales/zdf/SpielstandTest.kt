package de.pytales.zdf

import de.pytales.zdf.engine.GamePhase
import de.pytales.zdf.model.Geschlecht
import de.pytales.zdf.model.Pfad
import de.pytales.zdf.ui.state.SpielController
import de.pytales.zdf.ui.state.SpielstandSpeicher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpielstandTest {
    private val content = loadTestGameContent()

    private class Testspeicher(var text: String? = null) : SpielstandSpeicher {
        override fun lesen(): String? = text
        override fun schreiben(stand: String) { text = stand }
    }

    @Test
    fun nachNeustartBleibenFigurEntscheidungUndEinstellungenErhalten() {
        val speicher = Testspeicher()
        var spiel = SpielController(content, speicher = speicher)
        fun phase() = spiel.aktuellerZustand.gameState.phase

        fun neuOeffnen() {
            val vorher = spiel.aktuellerZustand
            spiel = SpielController(content, speicher = speicher)
            assertEquals(vorher, spiel.aktuellerZustand)
        }

        spiel.setzeReduzierteAnimationen(true)
        assertTrue(spiel.setzeDirektwahlAktiv(true))
        assertTrue(spiel.durchgangBeginnen())
        spiel.setzeRufname("  Lîse-Marie  ")
        assertTrue(spiel.waehleHerkunftEntwurf("arbeiterschaft"))
        assertTrue(spiel.waehleGeschlechtEntwurf(Geschlecht.MAENNLICH))
        assertTrue(spiel.waehleDirektPfadEntwurf(Pfad.FRONT))
        assertTrue(spiel.waehleGeschlechtEntwurf(Geschlecht.WEIBLICH))
        assertNull(spiel.aktuellerZustand.herkunftEntwurf.direktwahlPfad)
        assertFalse(spiel.waehleDirektPfadEntwurf(Pfad.FRONT))
        assertTrue(spiel.waehleAlterEntwurf(35))
        assertTrue(spiel.waehleDirektPfadEntwurf(Pfad.HEIMAT))
        neuOeffnen()
        assertTrue(spiel.bestaetigePerson())
        assertEquals("Lîse-Marie", spiel.aktuellerZustand.gameState.person?.vorname)
        val erwerb = assertIs<GamePhase.ErwerbWahl>(phase())
        val haushalt = erwerb.optionen.single { it.id == "haushalt" }
        assertTrue(spiel.markiereErwerb(haushalt.id))
        neuOeffnen()
        assertTrue(spiel.bestaetigeAusgewaehltenErwerb())
        neuOeffnen()
        assertTrue(spiel.starteKapitel())
        neuOeffnen()
        assertTrue(spiel.waehleOption(1))
        assertIs<GamePhase.EreignisAusgang>(phase())
        neuOeffnen()
        assertTrue(spiel.weiterNachAusgang())
        assertTrue(spiel.aktuellerZustand.gameState.protokoll.isNotEmpty())
        neuOeffnen()

        // Jede bereits gespielte Szene und der fertige Lebenslauf müssen einen Neustart überstehen.
        var schritte = 0
        while (phase() !is GamePhase.Abgeschlossen) {
            assertTrue(++schritte < 80, "Der Durchgang kommt nicht zum Abschluss.")
            when (phase()) {
                is GamePhase.KapitelStart -> assertTrue(spiel.starteKapitel())
                is GamePhase.KapitelAbschluss -> assertTrue(spiel.naechstesKapitelStarten())
                is GamePhase.EreignisAnzeige -> {
                    spiel.bearbeiteUebung()
                    assertTrue(spiel.waehleOption(1))
                }
                is GamePhase.EreignisAusgang -> assertTrue(spiel.weiterNachAusgang())
                else -> error("Unerwartete Phase nach der ersten Entscheidung")
            }
            neuOeffnen()
        }
        assertEquals("Lîse-Marie", spiel.aktuellerZustand.gameState.person?.vorname)

        spiel.verarbeiteZurueckTaste()
        assertTrue(spiel.durchgangNachBestaetigungVerlassen())
        neuOeffnen()
        assertIs<GamePhase.Start>(spiel.aktuellerZustand.gameState.phase)
        assertNull(spiel.aktuellerZustand.gameState.person)
        assertTrue(spiel.aktuellerZustand.reduzierteAnimationen)
    }

    @Test
    fun lesefehlerBlockiertKeinenNeuenDurchgang() {
        val speicher = Testspeicher("{")
        val spiel = SpielController(content, speicher = speicher)
        assertIs<GamePhase.Start>(spiel.aktuellerZustand.gameState.phase)
        assertNotNull(spiel.aktuellerZustand.speicherHinweis)
        assertTrue(spiel.durchgangBeginnen())
        assertNull(spiel.aktuellerZustand.speicherHinweis)
        assertEquals(spiel.aktuellerZustand, SpielController(content, speicher = speicher).aktuellerZustand)
    }

    @Test
    fun schreibfehlerBleibtSichtbarUndDerDurchgangSpielbar() {
        val gesperrt = object : SpielstandSpeicher {
            override fun lesen(): String? = null
            override fun schreiben(stand: String) { error("Speicher gesperrt") }
        }
        val spiel = SpielController(content, speicher = gesperrt)
        assertTrue(spiel.durchgangBeginnen())
        assertIs<GamePhase.HerkunftWahl>(spiel.aktuellerZustand.gameState.phase)
        assertNotNull(spiel.aktuellerZustand.speicherHinweis)
    }
}
