package de.pytales.zdf

import de.pytales.zdf.engine.GameEngine
import de.pytales.zdf.engine.GamePhase
import de.pytales.zdf.engine.GameState
import de.pytales.zdf.engine.ProtokollEintrag
import de.pytales.zdf.engine.TextResolver
import de.pytales.zdf.model.Pfad
import de.pytales.zdf.model.SpielModus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ErzaehlverlaufTest {
    private val content = loadTestGameContent()
    private val engine = GameEngine(content)

    private fun entscheide(state: GameState, id: String, option: Int): GameState {
        val karte = content.ereignisById.getValue(id)
        val text = TextResolver.aufloesen(karte.text, state.jahr, state.pfad, state.merkmale, content.merkmale.textPrioritaet)
        return engine.waehleOption(state.copy(phase = GamePhase.EreignisAnzeige(karte, text)), option)
    }

    @Test
    fun todesnachrichtGiltFuerDieselbePersonBisZumLebenslauf() {
        for (person in listOf("ehemann", "vater", "bruder")) {
            for (option in 0..1) {
                val imFeld = "${person}_im_feld"
                val gefallen = "${person}_gefallen"
                val vorBrief = engine.neuesSpiel(SpielModus.LANG).copy(merkmale = listOf(imFeld))
                val danach = entscheide(vorBrief, "heimat_todesnachricht", option)
                assertFalse(danach.hatMerkmal(imFeld))
                assertTrue(danach.hatMerkmal(gefallen))
                for (jahr in 1914..1919) {
                    val karten = engine.verfuegbareEreignisse(danach.copy(jahr = jahr)).map { it.id }
                    assertTrue(karten.none { it in setOf("heimat_1914_post", "heimat_unterstuetzung", "epilog_1919_rueckkehrer") })
                }
                val lauf = engine.erstelleLebenslauf(danach.copy(jahr = 1919))
                assertTrue(lauf.zeitleiste.any { it.merkmalId == gefallen })
                assertFalse(lauf.zeitleiste.any { it.merkmalId == imFeld })
            }
        }
    }

    @Test
    fun wahlentscheidungStehtNurNachDerGespieltenWahlImLebenslauf() {
        val state = engine.neuesSpiel().copy(jahr = 1919, merkmale = listOf("haushalt"))
        val karte = content.ereignisById.getValue("epilog_1919_wahl")
        for (option in karte.optionen.indices) {
            val lauf = engine.erstelleLebenslauf(entscheide(state, karte.id, option))
            val eintrag = lauf.zeitleiste.single { it.datum == "19. Januar 1919" }
            assertEquals(karte.optionen[option].titel, eintrag.quelle)
            assertTrue(if (option == 0) "Stimme abgegeben" in eintrag.text else "Kohlen geholt" in eintrag.text)
        }
        assertFalse(engine.erstelleLebenslauf(state).zeitleiste.any { it.datum == "19. Januar 1919" })
    }

    @Test
    fun datierteKartenBleibenChronologischAuchMitFreierSzeneDazwischen() {
        val start = engine.neuesSpiel(SpielModus.LANG).copy(jahr = 1918, pfad = Pfad.FRONT)
        val angebot = engine.verfuegbareEreignisse(start).map { it.id }
        assertTrue("front_1918_offensive" in angebot)
        assertFalse("front_1918_waffenstillstand" in angebot)
        val november = start.copy(
            ziehungenImKapitel = 1,
            protokoll = listOf(
                ProtokollEintrag(1918, "front_1918_kokarde", "Mit ihnen sprechen"),
                ProtokollEintrag(1918, "front_feldpost", "Ehrlich antworten"),
            ),
        )
        val letzteStation = engine.verfuegbareEreignisse(november).map { it.id }
        assertTrue("front_1918_waffenstillstand" in letzteStation)
        assertFalse("front_1918_offensive" in letzteStation)
    }
}
