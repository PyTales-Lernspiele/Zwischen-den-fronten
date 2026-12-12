package de.pytales.zdf.ui.state

import androidx.compose.runtime.Immutable
import de.pytales.zdf.audio.AudioRegelwerk
import de.pytales.zdf.audio.AudioZustand
import de.pytales.zdf.content.GameContent
import de.pytales.zdf.engine.GameEngine
import de.pytales.zdf.engine.GamePhase
import de.pytales.zdf.engine.GameState
import de.pytales.zdf.engine.KotlinRandomSource
import de.pytales.zdf.engine.RandomSource
import de.pytales.zdf.model.Geschlecht
import de.pytales.zdf.model.Pfad
import de.pytales.zdf.model.SpielModus
import de.pytales.zdf.model.WertSchluessel
import de.pytales.zdf.ui.theme.Schriftgroesse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Zwischenstand der Auswahl auf dem Bildschirm `HerkunftWahl`, bevor die Figur
 * verbindlich erzeugt wird (gestraffter 2–3-Klick-Einstieg).
 */
@Immutable
@Serializable
data class HerkunftEntwurf(
    val herkunftId: String? = null,
    val geschlecht: Geschlecht? = null,
    val alter: Int? = null,
    val direktwahlPfad: Pfad? = null,
    val rufname: String = "",
) {
    fun istVollstaendig(direktwahlAktiv: Boolean): Boolean =
        herkunftId != null &&
            geschlecht != null &&
            alter != null &&
            (!direktwahlAktiv || direktwahlPfad != null)
}

/**
 * Ergebnis einer System-Zurück-Aktion (z. B. Android-Zurück-Taste / Zurück-Geste).
 *
 * Setzt die pädagogische Leitplanke „Kein Zurück“ auch auf Android konsequent durch:
 * Es wird niemals zu einer vorherigen Karte oder Entscheidung zurückgesprungen.
 */
enum class ZurueckErgebnis {
    /** Ein offener Dialog (Sicherheitsabfrage, Einstellungen oder Grundsätze) wurde ruhig geschlossen. */
    DIALOG_GESCHLOSSEN,

    /** Eine geöffnete Befindens- oder Figuren-Erklärkarte wurde geschlossen. */
    ERKLAERKARTE_GESCHLOSSEN,

    /** Eine ruhige Sicherheitsabfrage zum Verlassen des Durchgangs wurde geöffnet. */
    SICHERHEITSABFRAGE_GEOEFFNET,

    /** Im Startmenü ohne offene Überlagerung greift das normale System-Zurück (App verlassen). */
    SYSTEM_STANDARD,
}

/**
 * Unveränderlicher Gesamt-UI-Zustand rund um [GameState] und globale UI-Einstellungen.
 */
@Immutable
@Serializable
data class SpielUiState(
    val gameState: GameState,
    val schriftgroesse: Schriftgroesse = Schriftgroesse.MITTEL,
    val reduzierteAnimationen: Boolean = false,
    val audioAktiv: Boolean = false,
    val audioLautstaerke: Float = AudioRegelwerk.STANDARD_LAUTSTAERKE,
    /** Kurze Archiv-Klangeffekte (Papier, Stift, Stempel); unabhängig von der Hintergrundmusik. */
    val klaengeAktiv: Boolean = true,
    val kopfleisteEingeklappt: Boolean = false,
    @Transient val einstellungenOffen: Boolean = false,
    @Transient val grundsaetzeOffen: Boolean = false,
    @Transient val aufgeklappteGrundsaetze: Set<String> = emptySet(),
    @Transient val ausgewaehlterWert: WertSchluessel? = null,
    @Transient val emotionDetailsOffen: Boolean = false,
    @Transient val verlassenDialogOffen: Boolean = false,
    val herkunftEntwurf: HerkunftEntwurf = HerkunftEntwurf(),
    val ausgewaehlterErwerbId: String? = null,
    val auffangnetzBestaetigt: Boolean = false,
    @Transient val speicherHinweis: String? = null,
) {
    val istImAuffangnetz: Boolean
        get() {
            val phase = gameState.phase
            return phase is GamePhase.Abgeschlossen &&
                phase.hartesEnde != null &&
                !auffangnetzBestaetigt
        }

    /** `true`, wenn eine Befindens- oder Figuren-Erklärkarte als Overlay geöffnet ist. */
    val hatOffeneErklaerKarte: Boolean
        get() = ausgewaehlterWert != null || emotionDetailsOffen

    /** `true` ab Einstieg (`HerkunftWahl`) bis vor dem Abschluss (`Abgeschlossen`). */
    val istImLaufendenDurchgang: Boolean
        get() = gameState.phase !is GamePhase.Start && gameState.phase !is GamePhase.Abgeschlossen

    /**
     * Gibt an, ob die System-Zurück-Taste abgefangen werden muss.
     * Im Startmenü ohne offenen Dialog bleibt sie frei für normales App-Verlassen.
     */
    val sollZurueckAbfangen: Boolean
        get() = verlassenDialogOffen ||
            einstellungenOffen ||
            grundsaetzeOffen ||
            hatOffeneErklaerKarte ||
            gameState.phase !is GamePhase.Start

    /**
     * Effektiver Audio-Zustand inkl. harter Musiksperre auf `front`, `etappe` und im Auffangnetz.
     */
    val audioZustand: AudioZustand
        get() = AudioRegelwerk.bestimmeZustand(
            gameState = gameState,
            audioAktiv = audioAktiv,
            lautstaerke = audioLautstaerke,
        )
}

/**
 * Testbarer, plattformunabhängiger Spiel-Controller rund um [GameEngine] und [GameState].
 *
 * Setzt die pädagogischen Leitplanken strikt durch:
 * - **Kein Zurück:** Alle Spielschritte laufen ausschließlich vorwärts durch die [GamePhase]-Kette.
 * - Speichert abgeschlossene Spielschritte und begonnene Übungen auf dem jeweiligen Gerät.
 * - **Genau zwei Entscheidungen:** Nur die zwei Optionen (Index 0 oder 1) des aktuellen Ereignisses sind wählbar.
 * - **Robuste Phasen-Prüfung:** Doppelklicks oder phasenfremde Aufrufe werden sicher ignoriert (`false`),
 *   statt den Durchgang abzubrechen.
 */
class SpielController(
    val engine: GameEngine,
    initialSchriftgroesse: Schriftgroesse = Schriftgroesse.MITTEL,
    initialReduzierteAnimationen: Boolean = false,
    initialAudioAktiv: Boolean = false,
    initialAudioLautstaerke: Float = AudioRegelwerk.STANDARD_LAUTSTAERKE,
    initialKopfleisteEingeklappt: Boolean = false,
    private val speicher: SpielstandSpeicher? = null,
) {
    constructor(
        content: GameContent,
        random: RandomSource = KotlinRandomSource(),
        initialSchriftgroesse: Schriftgroesse = Schriftgroesse.MITTEL,
        initialReduzierteAnimationen: Boolean = false,
        initialAudioAktiv: Boolean = false,
        initialAudioLautstaerke: Float = AudioRegelwerk.STANDARD_LAUTSTAERKE,
        initialKopfleisteEingeklappt: Boolean = false,
        speicher: SpielstandSpeicher? = null,
    ) : this(
        engine = GameEngine(content, random),
        speicher = speicher,
        initialSchriftgroesse = initialSchriftgroesse,
        initialReduzierteAnimationen = initialReduzierteAnimationen,
        initialAudioAktiv = initialAudioAktiv,
        initialAudioLautstaerke = initialAudioLautstaerke,
        initialKopfleisteEingeklappt = initialKopfleisteEingeklappt,
    )

    val content: GameContent
        get() = engine.content

    private val startZustand = SpielUiState(
        gameState = engine.neuesSpiel(),
        schriftgroesse = initialSchriftgroesse,
        reduzierteAnimationen = initialReduzierteAnimationen,
        audioAktiv = initialAudioAktiv,
        audioLautstaerke = AudioRegelwerk.begrenzeLautstaerke(initialAudioLautstaerke),
        kopfleisteEingeklappt = initialKopfleisteEingeklappt,
    )

    private var letzterSpielstand: String? = null
    private val _uiState = MutableStateFlow(
        runCatching {
            speicher?.lesen()?.let { text ->
                val geladen = Spielstand.dekodieren(text)
                letzterSpielstand = text
                val aktuell = engine.aktualisiereRollenkarte(geladen.gameState)
                if (aktuell == geladen.gameState) geladen else {
                    val neu = geladen.copy(gameState = aktuell)
                    val aktualisiert = Spielstand.kodieren(neu)
                    runCatching { requireNotNull(speicher).schreiben(aktualisiert) }
                        .fold(
                            onSuccess = { letzterSpielstand = aktualisiert; neu },
                            onFailure = { neu.copy(speicherHinweis = "Der aktualisierte Spielstand konnte nicht gesichert werden.") },
                        )
                }
            } ?: startZustand
        }.getOrElse { startZustand.copy(speicherHinweis = "Der letzte Spielstand konnte nicht geladen werden.") }
    )

    // Schreiben und Veröffentlichen erfolgen im selben UI-Aufruf, auch direkt vor einem Reload.
    private var zustand: SpielUiState
        get() = _uiState.value
        set(neu) {
            val fehler = runCatching {
                if (speicher != null) {
                    val text = Spielstand.kodieren(neu)
                    if (text != letzterSpielstand) {
                        speicher.schreiben(text)
                        letzterSpielstand = text
                    }
                }
            }.isFailure
            val hinweis = if (fehler) "Das Gerät konnte diesen Spielstand nicht sichern." else null
            _uiState.value = neu.copy(speicherHinweis = hinweis)
        }

    private fun aendereZustand(aenderung: (SpielUiState) -> SpielUiState) {
        zustand = aenderung(zustand)
    }

    val uiState: StateFlow<SpielUiState> = _uiState.asStateFlow()

    val aktuellerZustand: SpielUiState
        get() = _uiState.value

    // -------------------------------------------------------------------------
    // Globale UI-Einstellungen & Dialoge (jederzeit ruhig zugänglich)
    // -------------------------------------------------------------------------

    fun setzeSchriftgroesse(schriftgroesse: Schriftgroesse) {
        aendereZustand { it.copy(schriftgroesse = schriftgroesse) }
    }

    fun setzeReduzierteAnimationen(aktiv: Boolean) {
        aendereZustand { it.copy(reduzierteAnimationen = aktiv) }
    }

    fun toggleReduzierteAnimationen() {
        aendereZustand { it.copy(reduzierteAnimationen = !it.reduzierteAnimationen) }
    }

    fun setzeAudioAktiv(aktiv: Boolean) {
        aendereZustand { it.copy(audioAktiv = aktiv) }
    }

    fun toggleAudioAktiv() {
        aendereZustand { it.copy(audioAktiv = !it.audioAktiv) }
    }

    fun setzeKlaengeAktiv(aktiv: Boolean) {
        aendereZustand { it.copy(klaengeAktiv = aktiv) }
    }

    fun toggleKlaengeAktiv() {
        aendereZustand { it.copy(klaengeAktiv = !it.klaengeAktiv) }
    }

    fun setzeAudioLautstaerke(lautstaerke: Float) {
        val begrenzt = AudioRegelwerk.begrenzeLautstaerke(lautstaerke)
        aendereZustand { it.copy(audioLautstaerke = begrenzt) }
    }

    fun setzeKopfleisteEingeklappt(eingeklappt: Boolean) {
        aendereZustand { it.copy(kopfleisteEingeklappt = eingeklappt) }
    }

    fun toggleKopfleisteEingeklappt() {
        aendereZustand { it.copy(kopfleisteEingeklappt = !it.kopfleisteEingeklappt) }
    }

    fun einstellungenOeffnen() {
        aendereZustand {
            it.copy(
                einstellungenOffen = true,
                grundsaetzeOffen = false,
                ausgewaehlterWert = null,
                emotionDetailsOffen = false,
            )
        }
    }

    fun einstellungenSchliessen(): Boolean {
        val aktuell = _uiState.value
        if (!aktuell.einstellungenOffen) return false
        zustand = aktuell.copy(einstellungenOffen = false)
        return true
    }

    fun grundsaetzeOeffnen(): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.Start) return false
        zustand = aktuell.copy(
            grundsaetzeOffen = true,
            einstellungenOffen = false,
        )
        return true
    }

    fun grundsaetzeSchliessen(): Boolean {
        val aktuell = _uiState.value
        if (!aktuell.grundsaetzeOffen) return false
        zustand = aktuell.copy(grundsaetzeOffen = false)
        return true
    }

    fun waehleWertErklaerung(schluessel: WertSchluessel?) {
        aendereZustand {
            it.copy(
                ausgewaehlterWert = schluessel,
                emotionDetailsOffen = if (schluessel != null) false else it.emotionDetailsOffen,
            )
        }
    }

    fun setzeEmotionDetailsOffen(offen: Boolean) {
        aendereZustand {
            it.copy(
                emotionDetailsOffen = offen,
                ausgewaehlterWert = if (offen) null else it.ausgewaehlterWert,
            )
        }
    }

    /**
     * Schließt geöffnete Befindens- oder Figuren-Erklärkarten.
     * Gibt `true` zurück, wenn mindestens eine Karte geöffnet war.
     */
    fun schliesseErklaerKarten(): Boolean {
        val aktuell = _uiState.value
        if (!aktuell.hatOffeneErklaerKarte) return false
        zustand = aktuell.copy(
            ausgewaehlterWert = null,
            emotionDetailsOffen = false,
        )
        return true
    }

    /**
     * Verarbeitet die System-Zurück-Taste (insbesondere Android `BackHandler`) gemäß der
     * „Kein Zurück“-Leitplanke:
     * 1. Offene Sicherheitsabfrage, Einstellungen oder Grundsätze ruhig schließen.
     * 2. Geöffnete Befindens- oder Figuren-Erklärkarte schließen.
     * 3. Während eines laufenden oder abgeschlossenen Durchgangs niemals rückwärts navigieren,
     *    sondern eine ruhige Sicherheitsabfrage öffnen.
     * 4. Im Startmenü ohne Überlagerungen greift das normale System-Zurück.
     */
    fun verarbeiteZurueckTaste(): ZurueckErgebnis {
        val aktuell = _uiState.value
        return when {
            aktuell.verlassenDialogOffen -> {
                zustand = aktuell.copy(verlassenDialogOffen = false)
                ZurueckErgebnis.DIALOG_GESCHLOSSEN
            }

            aktuell.einstellungenOffen -> {
                zustand = aktuell.copy(einstellungenOffen = false)
                ZurueckErgebnis.DIALOG_GESCHLOSSEN
            }

            aktuell.grundsaetzeOffen -> {
                zustand = aktuell.copy(grundsaetzeOffen = false)
                ZurueckErgebnis.DIALOG_GESCHLOSSEN
            }

            aktuell.hatOffeneErklaerKarte -> {
                zustand = aktuell.copy(
                    ausgewaehlterWert = null,
                    emotionDetailsOffen = false,
                )
                ZurueckErgebnis.ERKLAERKARTE_GESCHLOSSEN
            }

            aktuell.gameState.phase is GamePhase.Start -> ZurueckErgebnis.SYSTEM_STANDARD

            else -> {
                zustand = aktuell.copy(verlassenDialogOffen = true)
                ZurueckErgebnis.SICHERHEITSABFRAGE_GEOEFFNET
            }
        }
    }

    fun verlassenDialogSchliessen(): Boolean {
        val aktuell = _uiState.value
        if (!aktuell.verlassenDialogOffen) return false
        zustand = aktuell.copy(verlassenDialogOffen = false)
        return true
    }

    /**
     * Bricht einen Durchgang ausschließlich nach ausdrücklicher Bestätigung in der
     * ruhigen Verlassen-Sicherheitsabfrage ab und kehrt sauber ins Startmenü zurück.
     * Globale Unterrichts- und Zugänglichkeits-Einstellungen bleiben erhalten.
     */
    fun durchgangNachBestaetigungVerlassen(): Boolean {
        val aktuell = _uiState.value
        if (!aktuell.verlassenDialogOffen) return false
        zustand = aktuell.copy(
            gameState = engine.neuesSpiel(
                modus = aktuell.gameState.modus,
                direktwahlAktiv = aktuell.gameState.direktwahlAktiv,
            ),
            einstellungenOffen = false,
            grundsaetzeOffen = false,
            ausgewaehlterWert = null,
            emotionDetailsOffen = false,
            verlassenDialogOffen = false,
            herkunftEntwurf = HerkunftEntwurf(),
            ausgewaehlterErwerbId = null,
            auffangnetzBestaetigt = false,
        )
        return true
    }

    // -------------------------------------------------------------------------
    // Startmenü (GamePhase.Start)
    // -------------------------------------------------------------------------

    fun waehleModus(modus: SpielModus): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.Start) return false
        zustand = aktuell.copy(
            gameState = engine.neuesSpiel(
                modus = modus,
                direktwahlAktiv = aktuell.gameState.direktwahlAktiv,
            ),
        )
        return true
    }

    fun setzeDirektwahlAktiv(aktiv: Boolean): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.Start) return false
        val erlaubt = content.herkunft.direktwahlOption.aktiv
        val effektiv = aktiv && erlaubt
        zustand = aktuell.copy(
            gameState = engine.neuesSpiel(
                modus = aktuell.gameState.modus,
                direktwahlAktiv = effektiv,
            ),
        )
        return true
    }

    fun toggleOnboardingGrundsatz(grundsatzId: String): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.Start) return false
        val existiert = content.konfiguration.onboarding.grundsaetze.any { it.id == grundsatzId }
        if (!existiert) return false

        val neu = if (grundsatzId in aktuell.aufgeklappteGrundsaetze) {
            aktuell.aufgeklappteGrundsaetze - grundsatzId
        } else {
            aktuell.aufgeklappteGrundsaetze + grundsatzId
        }
        zustand = aktuell.copy(aufgeklappteGrundsaetze = neu)
        return true
    }

    fun durchgangBeginnen(): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.Start) return false
        val naechster = engine.herkunftWahlOeffnen(
            state = aktuell.gameState,
            modus = aktuell.gameState.modus,
            direktwahlAktiv = aktuell.gameState.direktwahlAktiv,
        )
        zustand = aktuell.copy(
            gameState = naechster,
            einstellungenOffen = false,
            grundsaetzeOffen = false,
            ausgewaehlterWert = null,
            emotionDetailsOffen = false,
            verlassenDialogOffen = false,
            herkunftEntwurf = HerkunftEntwurf(),
            ausgewaehlterErwerbId = null,
            auffangnetzBestaetigt = false,
        )
        return true
    }

    // -------------------------------------------------------------------------
    // Gestraffter Einstieg: Herkunft, Musterung & Erwerbswahl
    // -------------------------------------------------------------------------

    fun waehleHerkunftEntwurf(herkunftId: String): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.HerkunftWahl) return false
        if (herkunftId !in content.herkunftById) return false
        zustand = aktuell.copy(
            herkunftEntwurf = aktuell.herkunftEntwurf.copy(herkunftId = herkunftId),
        )
        return true
    }

    fun setzeRufname(rufname: String) {
        if (zustand.gameState.phase is GamePhase.HerkunftWahl) {
            val bereinigt = rufname.filterNot(Char::isISOControl).take(48)
            zustand = zustand.copy(herkunftEntwurf = zustand.herkunftEntwurf.copy(rufname = bereinigt))
        }
    }

    fun waehleGeschlechtEntwurf(geschlecht: Geschlecht): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.HerkunftWahl) return false
        zustand = aktuell.copy(
            herkunftEntwurf = aktuell.herkunftEntwurf.copy(
                geschlecht = geschlecht,
                direktwahlPfad = aktuell.herkunftEntwurf.direktwahlPfad.takeUnless {
                    it == Pfad.FRONT && geschlecht == Geschlecht.WEIBLICH
                },
            ),
        )
        return true
    }

    fun waehleAlterEntwurf(alter: Int): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.HerkunftWahl) return false
        if (content.herkunft.jahrgaenge.none { it.alter == alter }) return false
        zustand = aktuell.copy(
            herkunftEntwurf = aktuell.herkunftEntwurf.copy(alter = alter),
        )
        return true
    }

    fun waehleDirektPfadEntwurf(pfad: Pfad): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.HerkunftWahl) return false
        if (!aktuell.gameState.direktwahlAktiv) return false
        if (pfad == Pfad.FRONT && aktuell.herkunftEntwurf.geschlecht == Geschlecht.WEIBLICH) return false
        zustand = aktuell.copy(
            herkunftEntwurf = aktuell.herkunftEntwurf.copy(direktwahlPfad = pfad),
        )
        return true
    }

    fun bestaetigePerson(): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.HerkunftWahl) return false
        val entwurf = aktuell.herkunftEntwurf
        if (!entwurf.istVollstaendig(aktuell.gameState.direktwahlAktiv)) return false

        return waehlePerson(
            herkunftId = requireNotNull(entwurf.herkunftId),
            geschlecht = requireNotNull(entwurf.geschlecht),
            alter = requireNotNull(entwurf.alter),
            rufname = entwurf.rufname,
            direktwahlPfad = if (aktuell.gameState.direktwahlAktiv) entwurf.direktwahlPfad else null,
        )
    }

    fun waehlePerson(
        herkunftId: String,
        geschlecht: Geschlecht,
        alter: Int,
        direktwahlPfad: Pfad? = null,
        rufname: String = "",
    ): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.HerkunftWahl) return false
        if (herkunftId !in content.herkunftById) return false
        if (direktwahlPfad != null && !content.herkunft.direktwahlOption.aktiv) return false

        val effektiverDirektPfad = if (aktuell.gameState.direktwahlAktiv) {
            direktwahlPfad ?: return false
        } else {
            direktwahlPfad
        }

        if (effektiverDirektPfad == Pfad.FRONT && geschlecht == Geschlecht.WEIBLICH) return false
        val naechster = engine.waehlePerson(
            state = aktuell.gameState,
            herkunftId = herkunftId,
            geschlecht = geschlecht,
            alter = alter,
            direktwahlPfad = effektiverDirektPfad,
            rufname = rufname,
        )
        zustand = aktuell.copy(
            gameState = naechster,
            ausgewaehlterWert = null,
            emotionDetailsOffen = false,
            verlassenDialogOffen = false,
            ausgewaehlterErwerbId = null,
        )
        return true
    }

    fun bestaetigeMusterung(): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.MusterungErgebnis) return false
        val naechster = engine.bestaetigeMusterung(aktuell.gameState)
        zustand = aktuell.copy(
            gameState = naechster,
            ausgewaehlterWert = null,
            emotionDetailsOffen = false,
            verlassenDialogOffen = false,
            ausgewaehlterErwerbId = null,
        )
        return true
    }

    fun markiereErwerb(erwerbId: String): Boolean {
        val aktuell = _uiState.value
        val phase = aktuell.gameState.phase as? GamePhase.ErwerbWahl ?: return false
        if (phase.optionen.none { it.id == erwerbId }) return false
        zustand = aktuell.copy(ausgewaehlterErwerbId = erwerbId)
        return true
    }

    fun bestaetigeAusgewaehltenErwerb(): Boolean {
        val erwerbId = _uiState.value.ausgewaehlterErwerbId ?: return false
        return waehleErwerb(erwerbId)
    }

    fun waehleErwerb(erwerbId: String): Boolean {
        val aktuell = _uiState.value
        val phase = aktuell.gameState.phase as? GamePhase.ErwerbWahl ?: return false
        if (phase.optionen.none { it.id == erwerbId }) return false
        val naechster = engine.waehleErwerb(aktuell.gameState, erwerbId)
        zustand = aktuell.copy(
            gameState = naechster,
            ausgewaehlterWert = null,
            emotionDetailsOffen = false,
            verlassenDialogOffen = false,
            ausgewaehlterErwerbId = null,
        )
        return true
    }

    // -------------------------------------------------------------------------
    // Kapitel- & Ereignisschleife (1914–1919)
    // -------------------------------------------------------------------------

    fun starteKapitel(): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.KapitelStart) return false
        val naechster = engine.starteKapitel(aktuell.gameState)
        zustand = aktuell.copy(
            gameState = naechster,
            ausgewaehlterWert = null,
            emotionDetailsOffen = false,
            verlassenDialogOffen = false,
            auffangnetzBestaetigt = false,
        )
        return true
    }

    fun untersucheFeld(index: Int): Boolean {
        val aktuell = zustand
        if (aktuell.gameState.phase !is GamePhase.EreignisAnzeige) return false
        val neu = engine.untersucheFeld(aktuell.gameState, index)
        if (neu == aktuell.gameState) return false
        zustand = aktuell.copy(gameState = neu)
        return true
    }

    fun waehleOption(optionIndex: Int): Boolean {
        val aktuell = _uiState.value
        val phase = aktuell.gameState.phase as? GamePhase.EreignisAnzeige ?: return false
        if (optionIndex !in phase.ereignis.optionen.indices) return false
        if (phase.ereignis.uebung?.fertig(aktuell.gameState.uebungsSpur) == false) return false
        val naechster = engine.waehleOption(aktuell.gameState, optionIndex)
        zustand = aktuell.copy(
            gameState = naechster,
            ausgewaehlterWert = null,
            emotionDetailsOffen = false,
            verlassenDialogOffen = false,
            auffangnetzBestaetigt = false,
        )
        return true
    }

    fun weiterNachAusgang(): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.EreignisAusgang) return false
        val naechster = engine.weiterNachAusgang(aktuell.gameState)
        zustand = aktuell.copy(
            gameState = naechster,
            ausgewaehlterWert = null,
            emotionDetailsOffen = false,
            verlassenDialogOffen = false,
            auffangnetzBestaetigt = false,
        )
        return true
    }

    fun naechstesKapitelStarten(): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.KapitelAbschluss) return false
        val naechster = engine.naechstesKapitelStarten(aktuell.gameState)
        zustand = aktuell.copy(
            gameState = naechster,
            ausgewaehlterWert = null,
            emotionDetailsOffen = false,
            verlassenDialogOffen = false,
        )
        return true
    }

    // -------------------------------------------------------------------------
    // Abschluss: Auffangnetz & Neuer Durchgang
    // -------------------------------------------------------------------------

    fun auffangnetzBestaetigen(): Boolean {
        val aktuell = _uiState.value
        val phase = aktuell.gameState.phase as? GamePhase.Abgeschlossen ?: return false
        if (phase.hartesEnde == null || aktuell.auffangnetzBestaetigt) return false
        zustand = aktuell.copy(
            auffangnetzBestaetigt = true,
            verlassenDialogOffen = false,
        )
        return true
    }

    /**
     * Startet nach abgeschlossenem Durchgang (regulär 1919 oder nach Auffangnetz) einen
     * frischen Durchgang im Startmenü. Globale Unterrichts- und Zugänglichkeits-Einstellungen
     * (`schriftgroesse`, `reduzierteAnimationen`, `audioAktiv`, `audioLautstaerke`,
     * `kopfleisteEingeklappt`, gewählter `modus` und `direktwahlAktiv`) bleiben erhalten.
     */
    fun neuerDurchgang(): Boolean {
        val aktuell = _uiState.value
        if (aktuell.gameState.phase !is GamePhase.Abgeschlossen) return false
        zustand = aktuell.copy(
            gameState = engine.neuesSpiel(
                modus = aktuell.gameState.modus,
                direktwahlAktiv = aktuell.gameState.direktwahlAktiv,
            ),
            einstellungenOffen = false,
            grundsaetzeOffen = false,
            ausgewaehlterWert = null,
            emotionDetailsOffen = false,
            verlassenDialogOffen = false,
            herkunftEntwurf = HerkunftEntwurf(),
            ausgewaehlterErwerbId = null,
            auffangnetzBestaetigt = false,
        )
        return true
    }
}
