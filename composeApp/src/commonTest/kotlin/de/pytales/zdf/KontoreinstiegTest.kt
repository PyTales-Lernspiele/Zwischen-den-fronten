package de.pytales.zdf

import de.pytales.zdf.engine.GameEngine
import de.pytales.zdf.engine.GamePhase
import de.pytales.zdf.engine.GameState
import de.pytales.zdf.engine.RandomSource
import de.pytales.zdf.model.Geschlecht
import de.pytales.zdf.model.MusterungsGrad
import de.pytales.zdf.model.MusterungsVermerk
import de.pytales.zdf.model.Pfad
import de.pytales.zdf.ui.state.SpielController
import de.pytales.zdf.ui.state.Spielstand
import de.pytales.zdf.ui.state.SpielstandSpeicher
import de.pytales.zdf.ui.state.UiStateMapper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KontoreinstiegTest {
    private val content = loadTestGameContent()

    private fun engine(vararg musterung: Int): GameEngine {
        // Erst Rufnamenvorschlag, Familienname, Friedensberuf, Körpergröße und Brustumfang.
        val wuerfe = ArrayDeque(listOf(0, 6, 0, 175, 82) + musterung.toList())
        val quelle = object : RandomSource {
            override fun nextInt(fromInclusive: Int, untilExclusive: Int): Int =
                (wuerfe.removeFirstOrNull() ?: fromInclusive).also { require(it in fromInclusive until untilExclusive) }
        }
        return GameEngine(content, quelle)
    }

    private fun tom(engine: GameEngine, direkt: Boolean): GameState {
        val wahl = engine.herkunftWahlOeffnen(engine.neuesSpiel(direktwahlAktiv = direkt))
        return engine.waehlePerson(
            wahl, "arbeiterschaft", Geschlecht.MAENNLICH, 35,
            direktwahlPfad = if (direkt) Pfad.HEIMAT else null, rufname = "Tom",
        ).also { assertEquals("Tom Pietsch", it.person?.vollerName) }
    }

    private fun ersterArbeitstag(engine: GameEngine, state: GameState): String {
        assertIs<GamePhase.ErwerbWahl>(state.phase)
        val start = engine.waehleErwerb(state, "verwaltung")
        assertIs<GamePhase.KapitelStart>(start.phase)
        assertEquals("Kontorist", start.person?.stand)
        val bruecke = engine.einstiegsbruecke(start)
        assertTrue("Kontor und Amtsstube" in bruecke, bruecke)

        val morgen = assertIs<GamePhase.EreignisAnzeige>(engine.starteKapitel(start).phase)
        assertEquals("rolle_verwaltung_1914", morgen.ereignis.id)
        assertTrue(bruecke in morgen.aufgeloesterText)
        assertTrue("Tom Pietsch" in morgen.aufgeloesterText)
        assertTrue("Rebekka Salomon" in morgen.aufgeloesterText)
        val bild = UiStateMapper.mapSzenenbild(content, morgen.ereignis, 1914, Pfad.HEIMAT)
        assertEquals("rolle_verwaltung_frueh", bild.bildId)
        val legende = assertNotNull(bild.legende)
        assertTrue("Rebekka Salomon" in legende.unterschrift)
        assertTrue("Besucherseite" in legende.unterschrift)
        assertTrue("Rebekka" in legende.alt)
        return bruecke
    }

    @Test
    fun direkteHeimatwahlMachtTomZumKontoristenOhneErfundenenMusterungsbescheid() {
        val engine = engine()
        val state = tom(engine, direkt = true)
        assertNull(state.person?.musterung)
        assertNull(state.person?.vermerk)
        val bruecke = ersterArbeitstag(engine, state)
        assertTrue("Direktwahl" in bruecke && "Heimat" in bruecke)
        assertFalse("zurückgestellt" in bruecke.lowercase(), bruecke)
        assertFalse("unabkömmlich" in bruecke.lowercase(), bruecke)
    }

    @Test
    fun offenGespeicherterMorgenZeigtNeueEinfuehrungBeiGleicherFigurUndVorgeschichte() {
        val engine = engine()
        val spiel = SpielController(engine)
        assertTrue(spiel.setzeDirektwahlAktiv(true))
        assertTrue(spiel.durchgangBeginnen())
        assertTrue(spiel.waehlePerson("arbeiterschaft", Geschlecht.MAENNLICH, 35, Pfad.HEIMAT, "Tom"))
        assertTrue(spiel.waehleErwerb("verwaltung"))
        assertTrue(spiel.starteKapitel())
        val neu = spiel.aktuellerZustand
        val phase = assertIs<GamePhase.EreignisAnzeige>(neu.gameState.phase)
        val alteFassung = "Am ersten Morgen im Gemeindeamt legst du ein frisches Stück violettes Löschpapier auf den Tisch."
        val alteKarte = phase.ereignis.copy(text = phase.ereignis.text.copy(standard = alteFassung))
        val alt = neu.copy(gameState = neu.gameState.copy(
            phase = phase.copy(ereignis = alteKarte, aufgeloesterText = alteFassung),
        ))
        val speicher = object : SpielstandSpeicher {
            var text = Spielstand.kodieren(alt)
            override fun lesen(): String = text
            override fun schreiben(stand: String) { text = stand }
        }
        val wiederDa = SpielController(engine, speicher = speicher)
        assertEquals(neu, wiederDa.aktuellerZustand)
        assertEquals(neu, Spielstand.dekodieren(speicher.text))
        assertTrue(wiederDa.waehleOption(1))
        val gespielt = wiederDa.aktuellerZustand.gameState
        assertEquals(1, gespielt.protokoll.count { it.ereignisId == phase.ereignis.id })
        assertEquals(gespielt, SpielController(engine, speicher = speicher).aktuellerZustand.gameState)
    }

    @Test
    fun derWegInsKontorFolgtTomsTatsaechlichemMusterungsbescheid() {
        data class Fall(val wurf: Int, val grad: MusterungsGrad, val vermerk: MusterungsVermerk?, val kennwort: String)
        val faelle = listOf(
            Fall(1, MusterungsGrad.KV, MusterungsVermerk.UK, "unabkömmlich"),
            Fall(65, MusterungsGrad.AV, null, "arbeitsverwendungsfähig"),
            Fall(87, MusterungsGrad.DU, null, "untauglich"),
            Fall(100, MusterungsGrad.KV, MusterungsVermerk.ZURUECK, "jahrgang"),
        )
        val bruecken = mutableSetOf<String>()
        for (fall in faelle) {
            val engine = engine(fall.wurf, if (fall.grad == MusterungsGrad.KV) 1 else 0)
            val meldung = tom(engine, direkt = false)
            assertEquals(GameEngine.EREIGNIS_EINSTIEG_MELDUNG, assertIs<GamePhase.EreignisAnzeige>(meldung.phase).ereignis.id)
            val state = engine.weiterNachAusgang(engine.waehleOption(meldung, 1))
            val bescheid = assertIs<GamePhase.MusterungErgebnis>(state.phase)
            assertEquals(Pfad.HEIMAT, bescheid.zielPfad)
            assertEquals(fall.grad, bescheid.daten.grad)
            assertEquals(fall.vermerk, bescheid.daten.vermerk)
            val bruecke = ersterArbeitstag(engine, engine.bestaetigeMusterung(state))
            assertTrue(fall.kennwort in bruecke.lowercase(), bruecke)
            assertFalse("Direktwahl" in bruecke)
            if (fall.vermerk == null) assertFalse("zurückgestellt" in bruecke)
            bruecken += bruecke
        }
        assertEquals(4, bruecken.size, "Jede Zuweisung hat einen anderen Grund.")
    }
}
