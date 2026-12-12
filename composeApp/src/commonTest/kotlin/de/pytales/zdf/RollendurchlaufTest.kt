package de.pytales.zdf

import de.pytales.zdf.engine.GameEngine
import de.pytales.zdf.engine.GamePhase
import de.pytales.zdf.engine.GameState
import de.pytales.zdf.engine.KotlinRandomSource
import de.pytales.zdf.engine.RandomSource
import de.pytales.zdf.model.Geschlecht
import de.pytales.zdf.model.Pfad
import de.pytales.zdf.model.SpielModus
import de.pytales.zdf.ui.components.figurenErinnerung
import de.pytales.zdf.ui.state.SpielController
import de.pytales.zdf.ui.state.SpielstandSpeicher
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RollendurchlaufTest {
    private val content = loadTestGameContent()

    private data class Einstieg(
        val rolle: String,
        val herkunft: String = "buergertum",
        val geschlecht: Geschlecht = Geschlecht.WEIBLICH,
        val direkt: Pfad? = null,
        val lazarettInEtappe: Boolean = false,
    )

    // Die reguläre Musterung des Adligen führt zu k. v. ohne u. k. (wie im Musterungstest).
    private fun zufall(einstieg: Einstieg): RandomSource {
        val rest = KotlinRandomSource(Random(1914))
        if (einstieg.rolle != "offizier") return rest
        val bisMusterung = ArrayDeque(listOf(0, 0, 0, 176, 88, 1, 99, 0))
        return object : RandomSource {
            override fun nextInt(fromInclusive: Int, untilExclusive: Int): Int {
                return if (bisMusterung.isEmpty()) rest.nextInt(fromInclusive, untilExclusive)
                else bisMusterung.removeFirst().coerceIn(fromInclusive, untilExclusive - 1)
            }
        }
    }

    private data class Verlauf(
        val state: GameState,
        val szenen: Map<Int, String>,
        val titel: Map<Int, String>,
        val entscheidungen: Map<Int, String>,
        val ausgaenge: Map<Int, String>,
    )

    private fun spiele(einstieg: Einstieg, option: Int = 0): Verlauf {
        val engine = GameEngine(content, zufall(einstieg))
        var state = engine.herkunftWahlOeffnen(engine.neuesSpiel(SpielModus.KURZ, einstieg.direkt != null))
        state = engine.waehlePerson(state, einstieg.herkunft, einstieg.geschlecht, 35, einstieg.direkt, rufname = "Jona")
        val person = assertNotNull(state.person)
        assertEquals("Jona", person.vorname)
        val jahre = content.rollen.getValue(einstieg.rolle).jahre
        val szenen = mutableMapOf<Int, String>()
        val titel = mutableMapOf<Int, String>()
        val entscheidungen = mutableMapOf<Int, String>()
        val ausgaenge = mutableMapOf<Int, String>()
        repeat(96) {
            assertEquals(person.vollerName, state.person?.vollerName)
            state = when (val phase = state.phase) {
                is GamePhase.ErwerbWahl -> {
                    assertTrue(phase.optionen.any { it.id == einstieg.rolle }, "Beruf fehlt bei der Wahl: ${einstieg.rolle}")
                    engine.waehleErwerb(state, einstieg.rolle)
                }
                is GamePhase.MusterungErgebnis -> engine.bestaetigeMusterung(state)
                is GamePhase.KapitelStart -> engine.starteKapitel(state)
                is GamePhase.EreignisAnzeige -> {
                    val wahl = if (phase.istEinstieg) {
                        if (phase.ereignis.id == GameEngine.EREIGNIS_EINSTIEG_ETAPPE && !einstieg.lazarettInEtappe) 1 else 0
                    } else {
                        assertEquals("rolle_${einstieg.rolle}_${state.jahr}", phase.ereignis.id)
                        val legende = assertNotNull(content.medienplan.rollenIllustrationen[phase.ereignis.bildId])
                        if (state.jahr == 1914) {
                            assertTrue("Jona" in phase.aufgeloesterText)
                            assertNull(content.figurenErinnerung(state))
                        }
                        val uebung = phase.ereignis.uebung
                        if (uebung != null && uebung.art != "wege") {
                            assertEquals(uebung.felder.size, legende.fundstellen.size)
                        }
                        if (einstieg.rolle == "lazarett" && state.jahr == 1915) {
                            assertEquals("rolle_lazarett_mitte", phase.ereignis.bildId)
                        }
                        if (einstieg.rolle == "ruestung" && state.jahr == 1918) {
                            val motiv = if (option == 0) "spaet" else "schluessel"
                            assertEquals("rolle_ruestung_$motiv", phase.ereignis.bildId)
                        }
                        assertTrue(phase.ereignis.quelle.url?.startsWith("https://") == true, "Quellenlink fehlt: ${phase.ereignis.id}")
                        assertFalse(phase.ereignis.quelle.voll.isNullOrBlank())
                        val erinnerung = jahre[state.jahr - 1914].rueckgriff
                        if (erinnerung != null && phase.ereignis.szenenTitel == jahre[state.jahr - 1914].titel) {
                            val gespielt = if (option == 0) erinnerung.a else erinnerung.b
                            val ungespielt = if (option == 0) erinnerung.b else erinnerung.a
                            val wortlaut = phase.aufgeloesterText
                            assertTrue(gespielt.replace("{name}", person.vorname) in wortlaut, "Rückgriff auf ${erinnerung.jahr} fehlt in ${phase.ereignis.id}")
                            assertFalse(ungespielt.replace("{name}", person.vorname) in wortlaut)
                        }
                        titel[state.jahr] = phase.ereignis.szenenTitel
                        assertNull(szenen.put(state.jahr, phase.aufgeloesterText))
                        assertEquals(state.jahr == 1919, phase.istFinale)
                        if (phase.istFinale) {
                            assertEquals(phase.ereignis.text.standard, phase.aufgeloesterText,
                                "Eine alte Einstiegskarte darf den persönlichen Rückblick nicht überlagern.")
                            val alt = phase.copy(aufgeloesterText = "Du hast auf den Einberufungsbefehl gewartet.\n\n${phase.aufgeloesterText}")
                            assertEquals(state, engine.aktualisiereRollenkarte(state.copy(phase = alt)))
                        }
                        entscheidungen[state.jahr] = phase.ereignis.optionen[option].titel
                        option
                    }
                    val vorbereitet = engine.bearbeiteUebung(state, option)
                    engine.waehleOption(vorbereitet, wahl)
                }
                is GamePhase.EreignisAusgang -> {
                    if (!phase.istEinstieg) {
                        ausgaenge[state.jahr] = phase.ausgangsText
                        val eintrag = assertNotNull(content.figurenErinnerung(state))
                        assertEquals(content.rollen.getValue(einstieg.rolle).person, eintrag.bezugsperson)
                        assertEquals(phase.option.titel, eintrag.wahl)
                        assertTrue(eintrag.ergebnis.isNotBlank() && eintrag.ergebnis in phase.ausgangsText)
                    }
                    engine.weiterNachAusgang(state)
                }
                is GamePhase.KapitelAbschluss -> engine.naechstesKapitelStarten(state)
                is GamePhase.Abgeschlossen -> {
                    assertNull(phase.hartesEnde, "${einstieg.rolle} endete im Jahr ${state.jahr}")
                    assertEquals((1914..1919).toList(), szenen.keys.toList())
                    for ((jahr, wahl) in entscheidungen) {
                        val eintrag = state.protokoll.single { it.ereignisId == "rolle_${einstieg.rolle}_${jahr}" }
                        assertEquals(wahl, eintrag.wahl)
                    }
                    return Verlauf(state, szenen, titel, entscheidungen, ausgaenge)
                }
                else -> error("Unerwartete Phase bei ${einstieg.rolle}: ${state.phase}")
            }
        }
        error("Der Durchgang kommt nicht zum Ende: ${einstieg.rolle}")
    }

    private val rollen = listOf(
        Einstieg("front", geschlecht = Geschlecht.MAENNLICH, direkt = Pfad.FRONT),
        Einstieg("offizier", "adel", Geschlecht.MAENNLICH),
        Einstieg("etappe", geschlecht = Geschlecht.MAENNLICH, direkt = Pfad.ETAPPE),
        Einstieg("ruestung", "arbeiterschaft"),
        Einstieg("lazarett"),
        Einstieg("landwirtschaft", "landbevoelkerung"),
        Einstieg("verwaltung"),
        Einstieg("haushalt", "landbevoelkerung"),
        Einstieg("wohlfahrt"),
    )

    @Test
    fun jedeRolleErreichtUeberDieFigurenwahlIhrEigenesEnde() {
        val verlaeufe = rollen.map { spiele(it) }
        for (jahr in 1914..1919) {
            assertEquals(rollen.size, verlaeufe.map { it.szenen.getValue(jahr) }.distinct().size, "Szenen im Jahr $jahr")
        }
        assertEquals(rollen.size, verlaeufe.map { it.ausgaenge.getValue(1919) }.distinct().size)
        val lazarettEtappe = spiele(Einstieg("lazarett", lazarettInEtappe = true))
        assertEquals(Pfad.ETAPPE, lazarettEtappe.state.pfad)
        val direkterLazarettdienst = spiele(Einstieg("lazarett", direkt = Pfad.ETAPPE))
        assertEquals(Pfad.ETAPPE, direkterLazarettdienst.state.pfad)
    }

    @Test
    fun jedeAngeboteneErwerbswahlHatEinenWegBis1919() {
        val engine = GameEngine(content, KotlinRandomSource(Random(1914)))
        fun erreichbar(state: GameState): Boolean = when (val phase = state.phase) {
            is GamePhase.KapitelStart -> erreichbar(engine.starteKapitel(state))
            is GamePhase.EreignisAnzeige -> phase.ereignis.optionen.indices.any { index ->
                erreichbar(engine.waehleOption(engine.bearbeiteUebung(state, index), index))
            }
            is GamePhase.EreignisAusgang -> erreichbar(engine.weiterNachAusgang(state))
            is GamePhase.KapitelAbschluss -> erreichbar(engine.naechstesKapitelStarten(state))
            is GamePhase.Abgeschlossen -> phase.hartesEnde == null && state.jahr == 1919
            else -> error("Die Erwerbswahl muss vor der Prüfung abgeschlossen sein.")
        }

        for (herkunft in content.herkunft.herkuenfte) for (geschlecht in Geschlecht.entries) {
            for (jahrgang in content.herkunft.jahrgaenge) {
                val start = engine.herkunftWahlOeffnen(engine.neuesSpiel(SpielModus.KURZ, true))
                val figur = engine.waehlePerson(start, herkunft.id, geschlecht, jahrgang.alter, Pfad.HEIMAT)
                val auswahl = assertIs<GamePhase.ErwerbWahl>(figur.phase)
                for (beruf in auswahl.optionen) {
                    assertTrue(
                        erreichbar(engine.waehleErwerb(figur, beruf.id)),
                        "Unvermeidbares vorzeitiges Ende bei ${herkunft.id}, $geschlecht, ${jahrgang.alter}, ${beruf.id}",
                    )
                }
            }
        }
    }

    @Test
    fun figurenkarteErinnertImLangenSpielAuchAnDieAlltagswahl() {
        val engine = GameEngine(content, KotlinRandomSource(Random(1914)))
        val beginn = engine.herkunftWahlOeffnen(engine.neuesSpiel(SpielModus.LANG, true))
        val figur = engine.waehlePerson(beginn, "arbeiterschaft", Geschlecht.WEIBLICH, 35, Pfad.HEIMAT)
        var state = engine.waehleErwerb(figur, "haushalt")
        repeat(16) {
            state = when (val phase = state.phase) {
                is GamePhase.KapitelStart -> engine.starteKapitel(state)
                is GamePhase.EreignisAnzeige -> engine.waehleOption(state, 1)
                is GamePhase.EreignisAusgang -> {
                    if (phase.ereignis.id == "heimat_1915_brotkarte") {
                        val zuletzt = assertNotNull(content.figurenErinnerung(state))
                        assertEquals(content.rollen.getValue("haushalt").person, zuletzt.bezugsperson)
                        assertEquals(phase.option.titel, zuletzt.wahl)
                        assertEquals(phase.ausgangsText, zuletzt.ergebnis)
                        return
                    }
                    engine.weiterNachAusgang(state)
                }
                is GamePhase.KapitelAbschluss -> engine.naechstesKapitelStarten(state)
                else -> error("Brotkarte vorzeitig verpasst")
            }
        }
        error("Keine Brotkarte nach dem Besuch bei Rosa")
    }

    @Test
    fun neueBildbeschriftungErhaeltSchonGeoeffneteSpuren() {
        val engine = GameEngine(content, KotlinRandomSource(Random(1914)))
        val beginn = engine.herkunftWahlOeffnen(engine.neuesSpiel(SpielModus.KURZ, true))
        val figur = engine.waehlePerson(beginn, "landbevoelkerung", Geschlecht.WEIBLICH, 35, Pfad.HEIMAT)
        var state = engine.waehleErwerb(figur, "landwirtschaft")
        repeat(2) {
            val ausgang = engine.waehleOption(engine.starteKapitel(state), 0)
            state = engine.naechstesKapitelStarten(engine.weiterNachAusgang(ausgang))
        }
        val teilwahl = engine.untersucheFeld(engine.starteKapitel(state), 1)
        val szene = assertIs<GamePhase.EreignisAnzeige>(teilwahl.phase)
        val uebung = assertNotNull(szene.ereignis.uebung)
        val alt = uebung.copy(felder = uebung.felder.map { listOf("Alte Beschriftung", it[1]) })
        val karte = szene.ereignis.copy(bildId = "rolle_landwirtschaft_frueh", uebung = alt)
        val frueher = teilwahl.copy(phase = szene.copy(ereignis = karte))
        assertEquals(teilwahl, engine.aktualisiereRollenkarte(frueher))
        val vertauscht = karte.copy(uebung = alt.copy(felder = alt.felder.reversed()))
        val unpassend = teilwahl.copy(phase = szene.copy(ereignis = vertauscht))
        assertEquals(unpassend, engine.aktualisiereRollenkarte(unpassend))
    }

    @Test
    fun versorgungMerktSichDieTeilwahlUndAlleVierWegeHabenEigeneFolgen() {
        var gespeicherterText: String? = null
        val speicher = object : SpielstandSpeicher {
            override fun lesen() = gespeicherterText
            override fun schreiben(stand: String) { gespeicherterText = stand }
        }
        var spiel = SpielController(content, speicher = speicher)
        assertTrue(spiel.setzeDirektwahlAktiv(true))
        assertTrue(spiel.durchgangBeginnen())
        assertTrue(spiel.waehlePerson("arbeiterschaft", Geschlecht.WEIBLICH, 35, direktwahlPfad = Pfad.HEIMAT))
        assertTrue(spiel.waehleErwerb("haushalt"))
        repeat(2) {
            assertTrue(spiel.starteKapitel())
            spiel.bearbeiteUebung()
            assertTrue(spiel.waehleOption(0))
            assertTrue(spiel.weiterNachAusgang())
            assertTrue(spiel.naechstesKapitelStarten())
        }
        assertTrue(spiel.starteKapitel())
        val szene = assertIs<GamePhase.EreignisAnzeige>(spiel.aktuellerZustand.gameState.phase)
        assertEquals("rolle_haushalt_1916", szene.ereignis.id)
        val uebung = assertNotNull(szene.ereignis.uebung)
        assertEquals("wege", uebung.art)
        assertFalse(spiel.waehleOption(0))
        val vorPlanung = assertNotNull(gespeicherterText)
        val ergebnisse = mutableSetOf<String>()
        for (weg in 0..1) for (kontakt in 2..3) {
            gespeicherterText = vorPlanung
            spiel = SpielController(content, speicher = speicher)
            assertTrue(spiel.untersucheFeld(weg))
            assertFalse(spiel.waehleOption(0))
            val teilwahl = spiel.aktuellerZustand.gameState
            // Die Vorgängerversion hat 1916 noch das erste Bild der Rolle gespeichert.
            gespeicherterText = assertNotNull(gespeicherterText).replace("rolle_haushalt_mitte", "rolle_haushalt_frueh")
            spiel = SpielController(content, speicher = speicher)
            assertEquals(teilwahl, spiel.aktuellerZustand.gameState)
            assertEquals(content.figurenErinnerung(teilwahl), content.figurenErinnerung(spiel.aktuellerZustand.gameState))
            assertTrue(spiel.untersucheFeld(kontakt))
            assertTrue(spiel.waehleOption(0))
            val ausgang = assertIs<GamePhase.EreignisAusgang>(spiel.aktuellerZustand.gameState.phase)
            ergebnisse.add(ausgang.ausgangsText)
        }
        assertEquals(4, ergebnisse.size, "Die gewählte Verbindung von Weg und Kontakt muss den Ausgang ändern.")
    }

    @Test
    fun gegensaetzlicheEntscheidungenVeraendernFolgeszenenUndEnde() {
        for (rolle in rollen) {
            val a = spiele(rolle, 0)
            val b = spiele(rolle, 1)
            assertEquals(a.state.person, b.state.person)
            assertEquals(a.szenen.getValue(1914), b.szenen.getValue(1914))
            assertNotEquals(a.entscheidungen.getValue(1914), b.entscheidungen.getValue(1914))
            assertTrue((1915..1918).any { a.titel[it] != b.titel[it] }, "Kein spielbarer Szenenwechsel für ${rolle.rolle}")
            assertNotEquals(a.szenen.getValue(1915), b.szenen.getValue(1915), "Das erste Versprechen muss nachwirken")
            assertNotEquals(a.ausgaenge.getValue(1919), b.ausgaenge.getValue(1919))
            assertNotEquals(
                assertIs<GamePhase.Abgeschlossen>(a.state.phase).lebenslauf.fazit,
                assertIs<GamePhase.Abgeschlossen>(b.state.phase).lebenslauf.fazit,
                "Der Lebenslauf muss die gespielten Wege unterscheiden",
            )
        }
    }
}
