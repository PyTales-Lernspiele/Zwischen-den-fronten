package de.pytales.zdf.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// Im Browser bleiben zusätzliche Ansichten im selben Accessibility-Baum.
val LocalDialogImSpiel = staticCompositionLocalOf { false }

@Composable
internal fun ArchivDialog(onDismissRequest: () -> Unit, inhalt: @Composable () -> Unit) {
    if (LocalDialogImSpiel.current) {
        val fokus = remember { FocusRequester() }
        LaunchedEffect(Unit) { fokus.requestFocus() }
        Box(
            modifier = Modifier.fillMaxSize().archivPapierHintergrund()
                .archivEscapeAktion(true, onDismissRequest).focusRequester(fokus).focusable(),
            contentAlignment = Alignment.Center,
        ) { inhalt() }
    } else {
        Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false), content = inhalt)
    }
}
