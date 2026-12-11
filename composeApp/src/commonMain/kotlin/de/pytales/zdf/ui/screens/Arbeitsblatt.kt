package de.pytales.zdf.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import de.pytales.zdf.model.Uebung
import de.pytales.zdf.ui.theme.ArchivTheme
import de.pytales.zdf.ui.theme.ArchivUebergaenge

@Composable
internal fun Arbeitsblatt(uebung: Uebung, spur: List<Int>, untersuchen: (Int) -> Unit, schliessen: () -> Unit) {
    val reduziert = ArchivTheme.reduzierteAnimationen
    AlertDialog(
        onDismissRequest = schliessen,
        containerColor = ArchivTheme.farben.papierHell,
        title = { Text(uebung.titel, fontFamily = FontFamily.Serif) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        onClick = { untersuchen(index) }, modifier = Modifier.fillMaxWidth(),
                    )
                    AnimatedVisibility(gewaehlt, enter = ArchivUebergaenge.aufklappEnter(reduziert),
                        exit = ArchivUebergaenge.aufklappExit(reduziert)) {
                        Text(feld[1], fontFamily = FontFamily.Serif, modifier = Modifier.padding(horizontal = 8.dp))
                    }
                }
                uebung.plan(spur)?.let { Text(it, color = ArchivTheme.farben.akzent, fontFamily = FontFamily.Serif) }
            }
        },
        confirmButton = {
            ArchivPrimaerKnopf(if (uebung.fertig(spur)) "Zur Entscheidung" else "Zur Szene", schliessen)
        },
    )
}
