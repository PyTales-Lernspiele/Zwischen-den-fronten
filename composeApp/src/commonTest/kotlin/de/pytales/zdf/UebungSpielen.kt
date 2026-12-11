package de.pytales.zdf

import de.pytales.zdf.engine.GameEngine
import de.pytales.zdf.engine.GamePhase
import de.pytales.zdf.engine.GameState
import de.pytales.zdf.ui.state.SpielController
import kotlin.test.assertTrue

private fun GamePhase.EreignisAnzeige.felderFuerDurchlauf(variante: Int): List<Int> {
    val aufgabe = ereignis.uebung ?: return emptyList()
    return if (aufgabe.art == "wege") listOf(variante, 2 + variante) else aufgabe.felder.indices.toList()
}

fun GameEngine.bearbeiteUebung(state: GameState, variante: Int): GameState {
    val szene = state.phase as GamePhase.EreignisAnzeige
    return szene.felderFuerDurchlauf(variante).fold(state) { zwischenstand, index ->
        untersucheFeld(zwischenstand, index)
    }
}

fun SpielController.bearbeiteUebung(variante: Int = 0) {
    val szene = aktuellerZustand.gameState.phase as GamePhase.EreignisAnzeige
    for (index in szene.felderFuerDurchlauf(variante)) assertTrue(untersucheFeld(index))
}
