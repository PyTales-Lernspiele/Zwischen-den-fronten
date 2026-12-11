package de.pytales.zdf.engine

import kotlinx.serialization.Serializable
import de.pytales.zdf.model.Ereignis
import de.pytales.zdf.model.EreignisOption
import de.pytales.zdf.model.Erwerbslage
import de.pytales.zdf.model.Geschlecht
import de.pytales.zdf.model.HartesEndeId
import de.pytales.zdf.model.Kapitel
import de.pytales.zdf.model.KapitelBogen
import de.pytales.zdf.model.MusterungsGrad
import de.pytales.zdf.model.MusterungsVermerk
import de.pytales.zdf.model.Nachklang
import de.pytales.zdf.model.Pfad
import de.pytales.zdf.model.SpielModus
import de.pytales.zdf.model.Stimmung
import de.pytales.zdf.model.WertSchluessel

/**
 * Erzeugte Personen- und Lebenslage der gespielten Figur (reine Anzeige & historische Rahmung).
 */
@Serializable
data class Lebenslage(
    val herkunftId: String,
    val herkunftTitel: String,
    val geschlecht: Geschlecht,
    val alter: Int,
    val jahrgang: Int,
    val vorname: String,
    val familienname: String,
    val friedensberuf: String,
    val stand: String,
    val heeresklasse: String,
    val groesseCm: Int,
    val brustumfangCm: Int,
    val pfad: Pfad,
    val musterung: MusterungsGrad? = null,
    val vermerk: MusterungsVermerk? = null,
    val befund: String? = null,
    val erwerbId: String? = null,
) {
    val vollerName: String
        get() = "$vorname $familienname".trim()
}

@Serializable
data class MusterungErgebnisDaten(
    val grad: MusterungsGrad,
    val vermerk: MusterungsVermerk?,
    val befund: String,
    val heeresklasse: String,
    val strenge: String,
)

@Serializable
data class VorgemerkteKette(
    val ereignisId: String,
    val abJahr: Int,
)

@Serializable
data class ProtokollEintrag(
    val jahr: Int,
    val ereignisId: String,
    val wahl: String,
    val nachklang: Nachklang? = null,
    val optionIndex: Int? = null,
    val erinnerung: String = "",
    val station: String = "",
    val plan: String? = null,
)

enum class EinstiegKontext {
    KEINER,
    MELDUNG,
    OFFIZIER,
    ETAPPE,
    ABSCHIED,
}

@Serializable
data class HartesEndeErgebnis(
    val id: HartesEndeId,
    val titel: String,
    val text: String,
    val jahr: Int,
)

/**
 * Abgeschlossene Spielphase für den UI-Zustandsautomaten.
 */
@Serializable
sealed interface GamePhase {
    @Serializable
    data object Start : GamePhase

    @Serializable
    data object HerkunftWahl : GamePhase

    @Serializable
    data class MusterungErgebnis(
        val daten: MusterungErgebnisDaten,
        val zielPfad: Pfad,
    ) : GamePhase

    @Serializable
    data class ErwerbWahl(
        val optionen: List<Erwerbslage>,
    ) : GamePhase

    @Serializable
    data class KapitelStart(
        val kapitel: Kapitel,
        val kapitelWirkung: Map<WertSchluessel, Int> = emptyMap(),
    ) : GamePhase

    @Serializable
    data class EreignisAnzeige(
        val ereignis: Ereignis,
        val aufgeloesterText: String,
        val istEinstieg: Boolean = false,
        val istFinale: Boolean = false,
    ) : GamePhase

    @Serializable
    data class EreignisAusgang(
        val ereignis: Ereignis,
        val gewaehlteOptionIndex: Int,
        val option: EreignisOption,
        val ausgangsText: String,
        val wertaenderungen: Map<WertSchluessel, Int>,
        val neueMerkmale: List<String>,
        val szenenText: String = ereignis.text.standard,
        val istEinstieg: Boolean = false,
        val istFinale: Boolean = false,
    ) : GamePhase

    @Serializable
    data class KapitelAbschluss(
        val kapitel: Kapitel,
        val bogen: KapitelBogen,
    ) : GamePhase

    @Serializable
    data class Abgeschlossen(
        val hartesEnde: HartesEndeErgebnis?,
        val lebenslauf: LebenslaufErgebnis,
    ) : GamePhase
}

/**
 * Unveränderlicher Gesamtzustand eines Spieldurchgangs.
 */
@Serializable
data class GameState(
    val phase: GamePhase = GamePhase.Start,
    val modus: SpielModus = SpielModus.KURZ,
    val direktwahlAktiv: Boolean = false,
    val direktwahlPfad: Pfad? = null,
    val jahr: Int = 1914,
    val pfad: Pfad = Pfad.HEIMAT,
    val person: Lebenslage? = null,
    val werte: Map<WertSchluessel, Int> = emptyMap(),
    val letzteAenderungen: Map<WertSchluessel, Int> = emptyMap(),
    val merkmale: List<String> = emptyList(),
    val gespielteEreignisse: List<String> = emptyList(),
    val vorgemerkteKetten: List<VorgemerkteKette> = emptyList(),
    val ziehungenImKapitel: Int = 0,
    val stimmungUeberschreibung: Stimmung? = null,
    val verdachtRuhig: Int = 0,
    val verdachtStand: Int = 0,
    val uebungsSpur: List<Int> = emptyList(),
    val protokoll: List<ProtokollEintrag> = emptyList(),
    val einstiegKontext: EinstiegKontext = EinstiegKontext.KEINER,
) {
    fun hatMerkmal(name: String): Boolean = name in merkmale
}
