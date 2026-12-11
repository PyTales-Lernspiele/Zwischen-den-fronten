package de.pytales.zdf

import androidx.compose.runtime.CompositionLocalProvider
import de.pytales.zdf.ui.components.LocalDialogImSpiel
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import de.pytales.zdf.ui.App

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport {
        CompositionLocalProvider(LocalDialogImSpiel provides true) { App() }
    }
}
