package de.pytales.zdf.ui.state

import androidx.compose.runtime.Composable
import kotlinx.browser.window

private const val SCHLUESSEL = "pytales.zwischen-den-fronten.spielstand"

@Composable
internal actual fun rememberSpielstandSpeicher(): SpielstandSpeicher = BrowserSpielstand

private object BrowserSpielstand : SpielstandSpeicher {
    override fun lesen(): String? = window.localStorage.getItem(SCHLUESSEL)
    override fun schreiben(stand: String) = window.localStorage.setItem(SCHLUESSEL, stand)
}
