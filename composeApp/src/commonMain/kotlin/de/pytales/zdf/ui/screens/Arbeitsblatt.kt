package de.pytales.zdf.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.pytales.zdf.ui.components.archivFokusRahmen
import de.pytales.zdf.ui.media.ArchivSzenenBild
import de.pytales.zdf.ui.state.SzenenbildUiState
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import de.pytales.zdf.model.Uebung
import de.pytales.zdf.ui.components.PlattformZurueckHandler
import de.pytales.zdf.ui.components.archivEscapeAktion
import de.pytales.zdf.ui.components.archivLiveHinweis
import de.pytales.zdf.ui.components.archivUeberschrift
import de.pytales.zdf.ui.theme.ArchivTheme
import de.pytales.zdf.ui.theme.ArchivUebergaenge

@Composable
internal fun Arbeitsblatt(
    uebung: Uebung,
    bild: SzenenbildUiState,
    spur: List<Int>,
    untersuchen: (Int) -> Unit,
    schliessen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduziert = ArchivTheme.reduzierteAnimationen
    val farben = ArchivTheme.farben
    val mitBild = uebung.art != "wege" && bild.legende?.fundstellen?.size == uebung.felder.size
    val ersterKnopf = remember { FocusRequester() }
    PlattformZurueckHandler(aktiv = true, onZurueck = schliessen)
    LaunchedEffect(Unit) { ersterKnopf.requestFocus() }

    Box(
        modifier = modifier.fillMaxSize().background(farben.papier).archivInhaltsSafeArea()
            .padding(horizontal = ArchivTheme.metrik.aussenAbstand, vertical = 10.dp)
            .archivEscapeAktion(aktiv = true, onEscape = schliessen),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
            color = farben.papierHell,
            contentColor = farben.tinte,
            border = BorderStroke(1.dp, farben.linieFein),
            shape = RoundedCornerShape(8.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(uebung.titel, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif,
                        modifier = Modifier.archivUeberschrift())
                    if (mitBild) {
                        Text(
                            if (uebung.art == "post") "Öffne die Post der Reihe nach. Beginne bei 1."
                            else "Wähle die beiden Spuren im Bild oder darunter. Wo fängst du an?",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        FundstellenBild(bild, uebung, spur, untersuchen)
                    }
                    uebung.felder.forEachIndexed { index, feld ->
                        if (uebung.art == "wege" && index % 2 == 0) {
                            Text(if (index == 0) "Welchen Weg nimmst du?" else "Wen bittest du um Hilfe?",
                                style = MaterialTheme.typography.titleSmall)
                        }
                        val gewaehlt = index in spur
                        ArchivSekundaerKnopf(
                            label = when {
                                gewaehlt -> "✓  " + feld.first()
                                mitBild -> "${index + 1}  " + feld.first()
                                else -> feld.first()
                            },
                            aktiviert = uebung.art != "post" || index <= spur.size,
                            onClick = { untersuchen(index) },
                            modifier = Modifier.fillMaxWidth().then(if (index == 0) Modifier.focusRequester(ersterKnopf) else Modifier),
                        )
                        AnimatedVisibility(gewaehlt, enter = ArchivUebergaenge.aufklappEnter(reduziert),
                            exit = ArchivUebergaenge.aufklappExit(reduziert)) {
                            Text(
                                feld[1],
                                fontFamily = FontFamily.Serif,
                                modifier = Modifier.padding(horizontal = 8.dp).archivLiveHinweis(),
                            )
                        }
                    }
                    uebung.plan(spur)?.let {
                        Text(it, color = farben.akzent, fontFamily = FontFamily.Serif, modifier = Modifier.archivLiveHinweis())
                    }
                }
                ArchivPrimaerKnopf(if (uebung.fertig(spur)) "Zur Entscheidung" else "Zur Szene", schliessen,
                    modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** Bildpunkte und Textknöpfe öffnen dieselben Fundstellen im gespeicherten Arbeitsblatt. */
@Composable
private fun FundstellenBild(
    bild: SzenenbildUiState,
    uebung: Uebung,
    spur: List<Int>,
    untersuchen: (Int) -> Unit,
) {
    val legende = bild.legende ?: return
    val farben = ArchivTheme.farben
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
        ArchivSzenenBild(bild.bildId, bild.schauplatzBild, legende.alt) {
            Text(legende.alt)
        }
        val radius = 23.dp
        legende.fundstellen.forEachIndexed { index, punkt ->
            val offen = index in spur
            val aktiv = uebung.art != "post" || index <= spur.size
            val hintergrund = when {
                offen -> farben.tinte
                aktiv -> farben.akzent
                else -> farben.papier
            }
            val links = (maxWidth * (punkt.x / 100f) - radius).coerceIn(0.dp, (maxWidth - radius * 2).coerceAtLeast(0.dp))
            val oben = (maxHeight * (punkt.y / 100f) - radius).coerceIn(0.dp, (maxHeight - radius * 2).coerceAtLeast(0.dp))
            Box(
                Modifier.offset(links, oben).size(radius * 2)
                    .archivFokusRahmen(eckRadius = radius)
                    .clickable(enabled = aktiv, role = Role.Button) { untersuchen(index) }
                    .semantics { contentDescription = "Im Bild · " + uebung.felder[index].first() }
                    .padding(6.dp)
                    .background(hintergrund, CircleShape)
                    .border(2.dp, farben.papierHell, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (offen) "✓" else (index + 1).toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (aktiv) farben.papierHell else farben.tinte,
                )
            }
        }
    }
}
