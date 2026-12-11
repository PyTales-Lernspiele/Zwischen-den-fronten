package de.pytales.zdf.engine

import de.pytales.zdf.content.GameContent
import de.pytales.zdf.model.*

fun GameContent.rolle(state: GameState): Rollenbogen? {
    val person = state.person ?: return null
    val id = person.erwerbId ?: when (state.pfad) {
        Pfad.FRONT -> if (state.hatMerkmal("offizier")) "offizier" else "front"
        Pfad.ETAPPE -> "etappe"
        Pfad.HEIMAT -> return null
    }
    return rollen.getValue(id)
}

private fun rollenId(rolle: Rollenbogen, jahr: Int) = "rolle_${rolle.id}_$jahr"

fun Rollenbogen.szene(state: GameState): Rollenszene {
    val regul = jahre[state.jahr - 1914]
    val alternative = regul.alternative ?: return regul
    val ausloeser = state.protokoll.lastOrNull { it.ereignisId == rollenId(this, alternative.jahr) }
    return if (ausloeser?.optionIndex == 1) alternative.szene else regul
}

fun GameContent.jahresSpur(state: GameState): String? {
    val rolle = rolle(state) ?: return null
    val eintraege = state.protokoll.filter { it.jahr == state.jahr - 1 }
    return listOfNotNull(
        eintraege.firstOrNull { it.ereignisId == rollenId(rolle, state.jahr - 1) }?.erinnerung,
        eintraege.lastOrNull()?.erinnerung,
    ).filter { it.isNotBlank() }.distinct().joinToString(" ").ifBlank { null }
}

fun GameEngine.rollenkarte(state: GameState, rolle: Rollenbogen, szene: Rollenszene, zusatz: Boolean): Ereignis {
    val name = requireNotNull(state.person).vorname
    fun einsetzen(text: String) = text.replace("{vollerName}", state.person.vollerName).replace("{name}", name)
    val jahr = state.jahr
    val id = rollenId(rolle, jahr)
    val rueckgriff = szene.rueckgriff?.let { frueher ->
        when (state.protokoll.lastOrNull { it.ereignisId == rollenId(rolle, frueher.jahr) }?.optionIndex) {
            0 -> frueher.a
            1 -> frueher.b
            else -> null
        }
    }
    val uebergang = when {
        zusatz -> null
        jahr == 1914 -> einstiegsbruecke(state)
        else -> content.jahresSpur(state)
    }
    val text = listOfNotNull(uebergang, rueckgriff, szene.text).joinToString("\n\n", transform = ::einsetzen)
    fun option(daten: List<String>, wirkung: Map<WertSchluessel, Int>): EreignisOption {
        val ausgang = einsetzen(daten[1])
        return EreignisOption(
            titel = einsetzen(daten[0]), beschreibung = "", ausgang = TextFassung(ausgang),
            erinnerung = einsetzen(daten[2]), wirkung = wirkung,
            nachklang = Nachklang(jahr, szene.titel, ausgang),
        )
    }
    val uebung = szene.uebung?.let {
        it.copy(titel = einsetzen(it.titel), felder = it.felder.map { feld -> feld.map(::einsetzen) },
            kombinationen = it.kombinationen.map(::einsetzen))
    }
    return Ereignis(
        id = if (zusatz) "${id}_vertiefung" else id,
        kategorie = if (jahr == 1919) EreignisKategorie.FINALE else EreignisKategorie.ALLTAG,
        jahre = listOf(jahr), pfade = listOf(state.pfad), ort = szene.ort ?: rolle.ort,
        schauplatzBild = "", bildId = "rolle_${rolle.id}_" + if (jahr < 1917) "frueh" else "spaet",
        kartentyp = when (uebung?.art) {
            "post" -> Kartentyp.FELDPOST
            "wege" -> Kartentyp.LEBENSMITTEL
            else -> Kartentyp.KARTE
        },
        kern = true, gewicht = 1, text = TextFassung(text),
        optionen = listOf(option(szene.a, szene.wirkungA), option(szene.b, szene.wirkungB)),
        quelle = rollenQuelle(rolle.id, jahr), szenenTitel = szene.titel, uebung = uebung,
    )
}

// Ergänzende Alltagsstationen haben einen konkreten Anlass in der gewählten Rolle.
// Jede Zeile benennt ihren Platz im Kalender und die persönliche Verbindung.
private val alltag = mapOf(
    ("haushalt" to 1915) to ("heimat_1915_brotkarte" to "»{name}, hast du auch für morgen noch Brot?« Rosas Frage geht dir nach, als du das Mehl für deine Kinder abwiegst."),
    ("landwirtschaft" to 1917) to ("heimat_1917_ablieferung" to "»{name}, sie sind da.« Hanne steht an der Scheunentür. Heute zählt jemand von der Kommission eure Vorräte."),
    ("ruestung" to 1916) to ("heimat_1916_rueben" to "»{name}, weißt du, was man aus denen machen kann?« Am Werktor hält dir Lene eine Rübe hin. In deiner Küche liegen die gleichen."),
    ("wohlfahrt" to 1915) to ("heimat_unterstuetzung" to "»{name}, dein Amt schließt gleich«, ruft Luise. Nach der Ausgabe gehst du selbst zum Schalter. Heute geht es um das Geld in deinem eigenen Haushalt."),
    ("verwaltung" to 1915) to ("heimat_unterstuetzung" to "Auf dem nächsten Zettel steht dein eigener Name: {name}. Nach Dienstschluss stehst du auf der anderen Seite des Schalters. Jetzt geht es um den Antrag deiner Familie."),
    ("front" to 1917) to ("front_ruhequartier" to "»{name}, pack dein Schreibzeug ein.« Für den nächsten Brief an Lene hast du einen anderen Platz. Eure Kompanie wird abgelöst."),
    ("offizier" to 1916) to ("front_ruhequartier" to "Julius tippt dir auf die Schulter. »{name}, hilfst du beim Tragen?« Im nächsten Quartier soll das Fotopapier endlich wieder trocken liegen."),
    ("etappe" to 1916) to ("etappe_brief_von_daheim" to "Zwischen den Belegen für Louise fällt dir ein anderer Umschlag auf. »An {name}« steht dort in der Schrift, die du von zu Hause kennst."),
)
fun GameEngine.zusatzAlltag(state: GameState, rolle: Rollenbogen): Ereignis? {
    val (id, anlass) = alltag[rolle.id to state.jahr] ?: return null
    val ev = verfuegbareEreignisse(state).find { it.id == id } ?: return null
    return ev.copy(
        szenenTitel = ev.ort,
        anlass = anlass.replace("{name}", requireNotNull(state.person).vorname),
        optionen = ev.optionen.map { it.copy(folgeEreignis = null) },
    )
}
