package de.pytales.zdf.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
    spur: List<Int>,
    untersuchen: (Int) -> Unit,
    schliessen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduziert = ArchivTheme.reduzierteAnimationen
    val farben = ArchivTheme.farben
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
                    if (uebung.art == "spuren") Text("Untersuche die Spuren in deiner Reihenfolge.")
                    uebung.felder.forEachIndexed { index, feld ->
                        if (uebung.art == "wege" && index % 2 == 0) {
                            Text(if (index == 0) "Welchen Weg nimmst du?" else "Wen bittest du um Hilfe?",
                                style = MaterialTheme.typography.titleSmall)
                        }
                        val gewaehlt = index in spur
                        ArchivSekundaerKnopf(
                            label = (if (gewaehlt) "✓  " else "") + feld.first(),
                            aktiviert = uebung.art != "post" || index <= spur.size,
                            onClick = { untersuchen(index) },
                            modifier = Modifier.fillMaxWidth().then(if (index == 0) Modifier.focusRequester(ersterKnopf) else Modifier),
                        )
                        AnimatedVisibility(gewaehlt, enter = ArchivUebergaenge.aufklappEnter(reduziert),
                            exit = ArchivUebergaenge.aufklappExit(reduziert)) {
                            Text(feld[1], fontFamily = FontFamily.Serif, modifier = Modifier.padding(horizontal = 8.dp))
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
